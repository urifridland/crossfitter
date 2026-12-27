@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.urifridland.crossfitter.core.ArboxClient
import com.urifridland.crossfitter.core.ArboxException
import com.urifridland.crossfitter.core.Backup
import com.urifridland.crossfitter.core.BenchmarkEntry
import com.urifridland.crossfitter.core.Booking
import com.urifridland.crossfitter.core.CoreJson
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.DaySerializer
import com.urifridland.crossfitter.core.DayWorkout
import com.urifridland.crossfitter.core.LiftEntry
import com.urifridland.crossfitter.core.RecordBook
import com.urifridland.crossfitter.core.Score
import com.urifridland.crossfitter.core.TestPrompt
import com.urifridland.crossfitter.core.WatchEntry
import com.urifridland.crossfitter.core.WatchSnapshot
import com.urifridland.crossfitter.core.WorkoutTrack
import com.urifridland.crossfitter.core.reminderMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** The entry being added or edited. */
sealed interface EntryForm {
    val isNew: Boolean

    data class Lift(val entry: LiftEntry, override val isNew: Boolean) : EntryForm
    data class Benchmark(val entry: BenchmarkEntry, override val isNew: Boolean) : EntryForm

    companion object {
        fun of(prompt: TestPrompt): EntryForm = when (val kind = prompt.kind) {
            is TestPrompt.Kind.LiftTest -> newLift(kind.liftId, kind.reps, prompt.day)
            is TestPrompt.Kind.BenchmarkTest -> newBenchmark(kind.benchmarkId, prompt.day)
        }

        fun newLift(id: String, reps: Int, day: Day = Day.now()) = Lift(LiftEntry(liftId = id, reps = reps, kg = 0.0, day = day), isNew = true)

        fun newBenchmark(id: String, day: Day = Day.now()) =
            Benchmark(BenchmarkEntry(benchmarkId = id, score = Score(com.urifridland.crossfitter.core.Benchmark.find(id)!!.kind, 0), day = day), isNew = true)
    }
}

/** All state of the app. Used on the main thread only. */
class AppModel(private val context: Context) {
    @Serializable
    private data class Saved(
        val book: RecordBook = RecordBook(),
        val workouts: List<DayWorkout> = emptyList(),
        val hiddenTracks: Set<String> = emptySet(),
        val dismissedPrompts: Set<String> = emptySet(),
        /** Prompts that already had a notification. */
        val remindedPrompts: Set<String> = emptySet(),
        val receivedFromWatch: List<String> = emptyList(),
        val reminderMinutes: Int = 20 * 60,
        val lastRefresh: Long? = null,
        val crossfitStart: Day? = null,
        val bookings: List<Booking>? = null,
        val backupUri: String? = null,
        val backupName: String? = null,
    )

    private var saved by mutableStateOf(Saved())
    var isSignedIn by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var refreshError by mutableStateOf<String?>(null)
        private set

    /** Set when the data file could not be used, so a broken file is never mistaken for an empty log. */
    var storageProblem by mutableStateOf<String?>(null)
        private set
    var backupProblem by mutableStateOf<String?>(null)
        private set
    var lastBackup by mutableStateOf<Instant?>(null)
        private set
    var form by mutableStateOf<EntryForm?>(null)

    private val scope = MainScope()
    private val file = AtomicFile(File(context.filesDir, "crossfitter.json"))
    private val arbox = ArboxClient()
    private val tokenStore = TokenStore(context)
    private val backupFile = BackupFile(context)
    private val reminders = Reminders(context)
    private val watch = WatchLink(context)
    private var writtenBackup: Backup? = null

    fun start() {
        load()
        isSignedIn = tokenStore.tokens != null
        if (isSignedIn) RefreshWorker.schedule(context)
        checkReminders()
        watch.send(watchSnapshot)
        watch.collectWaiting(::receiveFromWatch)
    }

    // Records

    val book get() = saved.book

    fun save(entry: LiftEntry) = update { it.copy(book = it.book.copy(lifts = it.book.lifts.filter { old -> old.id != entry.id } + entry)) }

    fun save(entry: BenchmarkEntry) =
        update { it.copy(book = it.book.copy(benchmarks = it.book.benchmarks.filter { old -> old.id != entry.id } + entry)) }

    fun delete(id: String) = update {
        it.copy(book = RecordBook(it.book.lifts.filter { entry -> entry.id != id }, it.book.benchmarks.filter { entry -> entry.id != id }))
    }

    /** Returns how many results were new. */
    fun importBook(other: RecordBook): Int {
        val new = book.newIn(other)
        update { it.copy(book = it.book + new) }
        return new.lifts.size + new.benchmarks.size
    }

    /** The watch may deliver an entry twice; one already received stays deleted if it was deleted here. */
    fun receiveFromWatch(entry: WatchEntry) {
        if (entry.id in saved.receivedFromWatch) return
        Log.i(TAG, "Received ${entry.path} from the watch")
        update {
            it.copy(
                receivedFromWatch = (it.receivedFromWatch + entry.id).takeLast(200),
                book = it.book + RecordBook(listOfNotNull(entry.lift), listOfNotNull(entry.benchmark)))
        }
    }

    // Workouts

    val lastRefresh: Instant? get() = saved.lastRefresh?.let(Instant::ofEpochMilli)

    val trackNames: List<String>
        get() = (saved.workouts.flatMap { it.tracks }.map { it.category } + saved.hiddenTracks).distinct().sorted()

    fun isTrackVisible(name: String) = name !in saved.hiddenTracks

    fun setTrack(name: String, visible: Boolean) =
        update { it.copy(hiddenTracks = if (visible) it.hiddenTracks - name else it.hiddenTracks + name) }

    var crossfitStart: Day?
        get() = saved.crossfitStart
        set(value) = update { it.copy(crossfitStart = value) }

    private val visibleWorkouts
        get() = saved.workouts.map { workout -> workout.copy(tracks = workout.tracks.filter { isTrackVisible(it.category) }) }

    fun tracks(day: Day): List<WorkoutTrack> = visibleWorkouts.firstOrNull { it.day == day }?.tracks.orEmpty()

    fun bookings(day: Day): List<Booking> = saved.bookings.orEmpty().filter { it.day == day }

    suspend fun signIn(email: String, password: String) {
        val tokens = withContext(Dispatchers.IO) { arbox.login(email, password) }
        tokenStore.store(tokens)
        isSignedIn = true
        RefreshWorker.schedule(context)
        scope.launch { refreshWorkouts() }
    }

    fun signOut() {
        endSession()
        refreshError = null
        update { it.copy(workouts = emptyList(), bookings = null, lastRefresh = null) }
    }

    private fun endSession() {
        tokenStore.clear()
        isSignedIn = false
        RefreshWorker.cancel(context)
    }

    fun opened() {
        writeBackup()
        checkReminders()
        val last = lastRefresh
        val isFresh = last != null && last.isAfter(Instant.now().minusSeconds(15 * 60)) && last.atZone(ZoneId.systemDefault()).toLocalDate() == Day.now()
        if (!isFresh || missingHistory().isNotEmpty()) scope.launch { refreshWorkouts() }
    }

    /** Past days never loaded, newest first. */
    private fun missingHistory(): List<Day> {
        val stored = saved.workouts.map { it.day }.toSet()
        return (1..HISTORY_DAYS).map { Day.now().minusDays(it) }.filter { it !in stored }
    }

    suspend fun refreshWorkouts() {
        val tokens = tokenStore.tokens ?: return
        if (isRefreshing) return
        isRefreshing = true
        val today = Day.now()
        try {
            val fetched = withContext(Dispatchers.IO) { (0..DAYS_AHEAD).map { arbox.workout(today.plusDays(it), tokens) } }
            if (tokenStore.tokens != tokens) return
            refreshError = null
            update { old ->
                old.copy(workouts = old.workouts.filter { it.day < today && it.day >= today.minusDays(HISTORY_DAYS) } + fetched,
                    lastRefresh = System.currentTimeMillis())
            }
            val bookings = withContext(Dispatchers.IO) { arbox.bookings(today.minusDays(PROMPT_DAYS), today.plusDays(DAYS_AHEAD), tokens) }
            if (tokenStore.tokens != tokens) return
            update { it.copy(bookings = bookings) }
            loadHistory(tokens)
        } catch (e: IOException) {
            Log.e(TAG, "Refreshing Arbox workouts from $today failed", e)
            if (tokenStore.tokens != tokens) return
            refreshError = if (e is ArboxException) e.message else "Arbox could not be reached: ${e.message}"
            if (e is ArboxException.SessionExpired) endSession()
        } finally {
            isRefreshing = false
        }
    }

    /** Yesterday is loaded again because coaches still edit it during the day. */
    private suspend fun loadHistory(tokens: ArboxClient.Tokens) {
        val days = (listOf(Day.now().minusDays(1)) + missingHistory()).distinct()
        val loaded = mutableListOf<DayWorkout>()
        try {
            withContext(Dispatchers.IO) { days.forEach { loaded += arbox.workout(it, tokens) } }
        } finally {
            if (tokenStore.tokens == tokens) {
                val replaced = loaded.map { it.day }.toSet()
                update { old -> old.copy(workouts = old.workouts.filter { it.day !in replaced } + loaded) }
                Log.i(TAG, "Loaded ${loaded.size} of ${days.size} past days back to ${days.last()}, now holding ${saved.workouts.size} days")
            }
        }
    }

    // Test reminders

    /** Tests from the past week up to today that have no result yet. */
    val duePrompts: List<TestPrompt> get() = prompts.filter { it.day <= Day.now() }

    private val prompts: List<TestPrompt>
        get() = TestPrompt.pending(
            visibleWorkouts.filter { it.day >= Day.now().minusDays(PROMPT_DAYS) }, book, saved.dismissedPrompts, crossfitStart, saved.bookings)

    fun dismiss(prompt: TestPrompt) = update { it.copy(dismissedPrompts = it.dismissedPrompts + prompt.id) }

    fun openPrompt(id: String) {
        val prompt = prompts.firstOrNull { it.id == id }
        if (prompt == null) Log.i(TAG, "Reminder $id opened, but its result is already logged or dismissed") else form = EntryForm.of(prompt)
    }

    var reminderMinutes: Int
        get() = saved.reminderMinutes
        set(value) = update { it.copy(reminderMinutes = value) }

    /** Posts today's reminders whose time has come, also when the phone was off at that moment, and sets the next alarm. */
    fun checkReminders() {
        val now = Instant.now()
        val prompts = prompts
        reminders.keepOnly(prompts.map { it.id }.toSet())
        val upcoming = prompts.filter { it.id !in saved.remindedPrompts && it.day >= Day.now() }.map { prompt ->
            val minutes = saved.bookings.orEmpty().reminderMinutes(prompt.day, saved.reminderMinutes)
            prompt to prompt.day.atTime(minutes / 60, minutes % 60).atZone(ZoneId.systemDefault()).toInstant()
        }
        val (due, later) = upcoming.partition { it.second <= now }
        if (due.isNotEmpty()) {
            val oldest = Day.now().minusDays(PROMPT_DAYS).toString()
            saved = saved.copy(remindedPrompts = saved.remindedPrompts.filter { it >= oldest }.toSet() + due.map { it.first.id })
            write()
            due.forEach { reminders.post(it.first) }
        }
        reminders.schedule(later.minOfOrNull { it.second })
    }

    // Backup file

    val backup get() = Backup(book, crossfitStart)
    val backupName get() = saved.backupName

    suspend fun linkBackup(uri: Uri) {
        val name = backupFile.link(uri)
        writtenBackup = null
        update { it.copy(backupUri = uri.toString(), backupName = name) }
    }

    suspend fun openBackup(uri: Uri) {
        val backup = backupFile.read(uri)
        val added = importBook(backup.book)
        if (crossfitStart == null) crossfitStart = backup.crossfitStart
        Log.i(TAG, "Opened backup $uri: ${backup.lifts.size} lifts, ${backup.benchmarks.size} benchmark results, $added new")
        linkBackup(uri)
    }

    fun unlinkBackup() {
        saved.backupUri?.let { backupFile.unlink(it.toUri()) }
        writtenBackup = null
        lastBackup = null
        backupProblem = null
        update { it.copy(backupUri = null, backupName = null) }
    }

    private fun writeBackup() {
        val backup = backup
        val uri = saved.backupUri ?: return
        if (backup == writtenBackup) return
        writtenBackup = backup
        scope.launch {
            try {
                backupFile.write(backup, uri.toUri())
                if (saved.backupUri != uri) return@launch
                lastBackup = Instant.now()
                backupProblem = null
                Log.i(TAG, "Wrote ${backup.lifts.size} lifts and ${backup.benchmarks.size} benchmark results to $uri")
            } catch (e: Exception) {
                // Storage providers throw IOException, SecurityException or IllegalArgumentException for a file that is gone.
                Log.e(TAG, "Writing ${backup.lifts.size} lifts to backup $uri failed", e)
                if (saved.backupUri != uri) return@launch
                if (writtenBackup == backup) writtenBackup = null
                backupProblem = "The file was not updated: ${e.message}"
            }
        }
    }

    // Storage

    private fun load() {
        if (!file.baseFile.exists()) return
        try {
            saved = CoreJson.decodeFromString(Saved.serializer(), file.readFully().decodeToString())
            Log.i(TAG, "Loaded ${book.lifts.size} lifts and ${book.benchmarks.size} benchmark results from ${file.baseFile}")
        } catch (e: SerializationException) {
            setAside(e)
        } catch (e: IOException) {
            setAside(e)
        }
    }

    private fun setAside(reason: Exception) {
        val copy = File(context.filesDir, "crossfitter-unreadable-${TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis())}.json")
        val moved = file.baseFile.renameTo(copy)
        Log.e(TAG, "Could not read ${file.baseFile}, moved to $copy: $moved", reason)
        storageProblem = if (moved) "Your saved log could not be read. It was kept as ${copy.name}." else "Your saved log could not be read or set aside."
    }

    private fun update(change: (Saved) -> Saved) {
        saved = change(saved)
        write()
        writeBackup()
        watch.send(watchSnapshot)
        checkReminders()
    }

    private fun write() {
        try {
            file.writeBytes(CoreJson.encodeToString(Saved.serializer(), saved).toByteArray())
            storageProblem = null
        } catch (e: IOException) {
            Log.e(TAG, "Could not save ${book.lifts.size} lifts and ${book.benchmarks.size} benchmark results to ${file.baseFile}", e)
            storageProblem = "Your last change was not saved: ${e.message}"
        }
    }

    private val watchSnapshot
        get() = WatchSnapshot(book, visibleWorkouts.filter { it.day >= Day.now() }, saved.receivedFromWatch, crossfitStart)

    companion object {
        private const val TAG = "AppModel"
        const val HISTORY_DAYS = 30L
        const val DAYS_AHEAD = 6L
        private const val PROMPT_DAYS = 7L
    }
}
