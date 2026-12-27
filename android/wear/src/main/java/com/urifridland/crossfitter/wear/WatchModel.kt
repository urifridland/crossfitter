package com.urifridland.crossfitter.wear

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.urifridland.crossfitter.core.BenchmarkEntry
import com.urifridland.crossfitter.core.CoreJson
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.LiftEntry
import com.urifridland.crossfitter.core.RecordBook
import com.urifridland.crossfitter.core.WatchEntry
import com.urifridland.crossfitter.core.WatchSnapshot
import com.urifridland.crossfitter.core.WorkoutTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException

private const val TAG = "WatchModel"

class WatchApp : Application() {
    lateinit var model: WatchModel
        private set

    override fun onCreate() {
        super.onCreate()
        model = WatchModel(this)
    }
}

/** Shows the phone's last snapshot plus whatever was logged here and has not reached the phone yet. */
class WatchModel(context: Context) {
    @Serializable
    private data class Saved(val snapshot: WatchSnapshot = WatchSnapshot(), val pending: RecordBook = RecordBook())

    private val file = AtomicFile(File(context.filesDir, "watch.json"))
    private val client = Wearable.getDataClient(context)
    private var saved by mutableStateOf(load())

    init {
        client.getDataItems("wear://*${WatchSnapshot.PATH}".toUri()).addOnSuccessListener { items ->
            items.use { it.firstOrNull()?.data?.let(::receive) }
        }.addOnFailureListener { Log.w(TAG, "Looking for a stored phone snapshot failed", it) }
    }

    val book get() = saved.snapshot.book + saved.pending
    val crossfitStart get() = saved.snapshot.crossfitStart

    fun tracks(day: Day): List<WorkoutTrack> = saved.snapshot.workouts.firstOrNull { it.day == day }?.tracks.orEmpty()

    fun add(entry: LiftEntry) = add(WatchEntry(lift = entry))
    fun add(entry: BenchmarkEntry) = add(WatchEntry(benchmark = entry))

    private fun add(entry: WatchEntry) {
        update(saved.copy(pending = saved.pending + RecordBook(listOfNotNull(entry.lift), listOfNotNull(entry.benchmark))))
        // Stored by the system and delivered later when the phone is out of reach.
        client.putDataItem(PutDataRequest.create(entry.path).setData(entry.encoded()).setUrgent())
            .addOnSuccessListener { Log.i(TAG, "Queued ${entry.path} for the phone") }
            .addOnFailureListener { Log.e(TAG, "Queueing ${entry.path} for the phone failed", it) }
    }

    fun receive(data: ByteArray) {
        val snapshot = try {
            WatchSnapshot.decode(data)
        } catch (e: SerializationException) {
            Log.e(TAG, "Could not decode a ${data.size} byte phone snapshot", e)
            return
        }
        val pending = saved.pending
        val received = snapshot.receivedIds.toSet()
        val left = RecordBook(pending.lifts.filter { it.id !in received }, pending.benchmarks.filter { it.id !in received })
        Log.i(TAG, "Received snapshot: ${snapshot.book.lifts.size} lifts, ${snapshot.book.benchmarks.size} benchmark results, still pending ${left.lifts.size + left.benchmarks.size}")
        update(Saved(snapshot, left))
    }

    private fun load(): Saved {
        if (!file.baseFile.exists()) return Saved()
        return try {
            CoreJson.decodeFromString(Saved.serializer(), file.readFully().decodeToString())
        } catch (e: SerializationException) {
            Log.e(TAG, "Could not read ${file.baseFile}, waiting for a new phone snapshot", e)
            Saved()
        }
    }

    private fun update(new: Saved) {
        saved = new
        val stream = file.startWrite()
        try {
            stream.write(CoreJson.encodeToString(Saved.serializer(), new).toByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            Log.e(TAG, "Could not save ${new.pending.lifts.size} pending lifts and ${new.pending.benchmarks.size} pending benchmark results to ${file.baseFile}", e)
        }
    }
}

class PhoneListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            val data = event.dataItem.data
            if (event.type == DataEvent.TYPE_CHANGED && data != null) runBlocking(Dispatchers.Main) { (application as WatchApp).model.receive(data) }
        }
    }
}
