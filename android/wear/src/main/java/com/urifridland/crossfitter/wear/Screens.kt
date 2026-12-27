package com.urifridland.crossfitter.wear

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Picker
import androidx.wear.compose.material3.PickerGroup
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.rememberPickerState
import com.urifridland.crossfitter.core.Benchmark
import com.urifridland.crossfitter.core.BenchmarkEntry
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.GroupMatch
import com.urifridland.crossfitter.core.Lift
import com.urifridland.crossfitter.core.LiftEntry
import com.urifridland.crossfitter.core.Score
import com.urifridland.crossfitter.core.WorkoutLine
import com.urifridland.crossfitter.core.WorkoutPart
import com.urifridland.crossfitter.core.kgText
import com.urifridland.crossfitter.core.roundToPlates
import com.urifridland.crossfitter.core.short
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private val Day.short: String get() = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT))

@Composable
private fun ListScreen(title: String, content: TransformingLazyColumnScope.() -> Unit) {
    val state = rememberTransformingLazyColumnState()
    ScreenScaffold(state) { padding ->
        TransformingLazyColumn(Modifier.fillMaxSize(), state, padding) {
            item { ListHeader { Text(title, textAlign = TextAlign.Center) } }
            content()
        }
    }
}

@Composable
private fun Secondary(text: String) =
    Text(text, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Notice(text: String) = Text(text, Modifier.fillMaxWidth().padding(horizontal = 14.dp), MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Accent(text: String) =
    Text(text, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

@Composable
fun Menu(model: WatchModel, open: (String) -> Unit) = ListScreen("Crossfitter") {
    item { MenuButton("Workout", R.drawable.ic_calendar) { open("workout") } }
    item { MenuButton("Lifts", R.drawable.ic_dumbbell) { open("lifts") } }
    item { MenuButton("Benchmarks", R.drawable.ic_timer) { open("benchmarks") } }
    if (model.book.isEmpty) item { Notice("Open Crossfitter on your phone to sync your PRs.") }
}

@Composable
private fun MenuButton(label: String, @DrawableRes icon: Int, open: () -> Unit) =
    FilledTonalButton(open, Modifier.fillMaxWidth(), icon = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) }) { Text(label) }

@Composable
fun WorkoutScreen(model: WatchModel) {
    var day by rememberSaveable { mutableStateOf(Day.now()) }
    val tracks = model.tracks(day)
    val start = model.crossfitStart
    val parts = remember(tracks, start, day) { tracks.flatMap { WorkoutPart.of(it, start, day) } }
    key(day) {
        ListScreen(if (day == Day.now()) "Today" else day.format(DateTimeFormatter.ofPattern("EEE d"))) {
            if (tracks.isEmpty()) item { Notice("No workout synced for this day.") }
            for (part in parts) {
                item { ListHeader { Text(part.title) } }
                part.headline?.let { item { LineView(model, it, MaterialTheme.typography.titleMedium) } }
                items((part.lines + part.notes).filter { !it.isBlank && it.group != GroupMatch.OTHER }) { LineView(model, it, MaterialTheme.typography.bodyMedium) }
            }
            if (day < Day.now().plusDays(6)) item { CompactButton({ day = day.plusDays(1) }) { Text("Next day") } }
            if (day > Day.now()) item { CompactButton({ day = day.minusDays(1) }) { Text("Previous day") } }
        }
    }
}

@Composable
private fun LineView(model: WatchModel, line: WorkoutLine, style: TextStyle) = Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
    Text(line.text, style = style)
    line.targets.forEach { target ->
        val load = target.loadText(model.book)
        if (load != null) Accent(load) else Secondary("No ${Lift.nameOf(target.liftId)} PR yet")
    }
    line.sets.forEach { set ->
        val reference = set.reference(model.book)
        if (reference == null) Secondary(set.missingText) else {
            Accent(reference.entry.kg.kgText)
            Secondary(reference.label)
        }
    }
}

@Composable
private fun RecordButton(name: String, best: String?, open: () -> Unit) =
    FilledTonalButton(open, Modifier.fillMaxWidth(), secondaryLabel = best?.let { { Text(it, color = MaterialTheme.colorScheme.primary) } }) { Text(name) }

@Composable
fun LiftsScreen(model: WatchModel, open: (String) -> Unit) {
    val recorded = model.book.lifts.map { it.liftId }.toSet()
    val (mine, others) = Lift.all.partition { it.id in recorded }
    ListScreen("Lifts") {
        items(mine) { lift -> RecordButton(lift.name, model.book.bestLift(lift.id, 1)?.let { "1RM ${it.kg.kgText}" }) { open("lift/${lift.id}") } }
        item { ListHeader { Text("Not recorded yet") } }
        items(others) { lift -> RecordButton(lift.name, null) { open("lift/${lift.id}") } }
    }
}

@Composable
fun LiftScreen(model: WatchModel, lift: Lift, open: (String) -> Unit) = ListScreen(lift.name) {
    items(Lift.trackedReps) { reps ->
        val best = model.book.bestLift(lift.id, reps)
        FilledTonalButton(
            { open("lift/${lift.id}/$reps") }, Modifier.fillMaxWidth(),
            secondaryLabel = best?.day?.let { day -> { Text(day.short) } },
        ) {
            Text("${reps}RM", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start)
            Text(best?.kg?.kgText ?: "Add", color = if (best == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun AddLift(model: WatchModel, lift: Lift, reps: Int, close: () -> Unit) {
    val initial = remember { model.book.workingMax(lift.id, reps)?.let { roundToPlates(it.kg) } ?: 40.0 }
    val state = rememberPickerState(800, initiallySelectedIndex = ((initial * 2).roundToInt() - 1).coerceIn(0, 799), shouldRepeatOptions = false)
    fun kg(index: Int) = (index + 1) / 2.0
    AddScreen(true, {
        model.add(LiftEntry(liftId = lift.id, reps = reps, kg = kg(state.selectedOptionIndex), day = Day.now()))
        close()
    }, {
        Text("${lift.name} ${reps}RM", Modifier.padding(horizontal = 32.dp), MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
    }) {
        Picker(state, { kg(state.selectedOptionIndex).kgText }, Modifier.width(110.dp).height(80.dp)) { PickerText(kg(it).short(), it == selectedOptionIndex) }
        Text("kg", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AddScreen(isEnabled: Boolean, save: () -> Unit, header: @Composable () -> Unit, picker: @Composable () -> Unit) =
    ScreenScaffold {
        Column(Modifier.fillMaxSize().padding(top = 20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            header()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { picker() }
            CompactButton(save, enabled = isEnabled) { Text("Save for today") }
        }
    }

@Composable
private fun PickerText(text: String, isSelected: Boolean) = Text(
    text, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun BenchmarksScreen(model: WatchModel, open: (String) -> Unit) {
    val recorded = model.book.benchmarks.map { it.benchmarkId }.toSet()
    val (mine, others) = Benchmark.all.partition { it.id in recorded }
    ListScreen("Benchmarks") {
        items(mine) { RecordButton(it.name, model.book.bestBenchmark(it.id)?.score?.formatted) { open("benchmark/${it.id}") } }
        item { ListHeader { Text("Not recorded yet") } }
        items(others) { RecordButton(it.name, null) { open("benchmark/${it.id}") } }
    }
}

@Composable
fun BenchmarkScreen(model: WatchModel, benchmark: Benchmark, open: (String) -> Unit) {
    val best = model.book.bestBenchmark(benchmark.id)
    ListScreen(benchmark.name) {
        item { Button({ open("benchmark/${benchmark.id}/add") }, Modifier.fillMaxWidth()) { Text("Add result") } }
        items(model.book.benchmarkHistory(benchmark.id)) { entry ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.score.formatted, style = MaterialTheme.typography.titleMedium)
                    if (entry.id == best?.id) Icon(painterResource(R.drawable.ic_trophy), "Personal record", Modifier.height(16.dp), MaterialTheme.colorScheme.primary)
                }
                Secondary(listOf(entry.day?.short ?: "No date", entry.note).filter { it.isNotEmpty() }.joinToString(" · "))
            }
        }
        if (benchmark.details.isNotEmpty()) item { Text(benchmark.details, Modifier.fillMaxWidth().padding(horizontal = 14.dp), style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
fun AddBenchmark(model: WatchModel, benchmark: Benchmark, close: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(benchmark.kind) }
    key(kind) {
        val main = rememberPickerState(if (kind == Score.Kind.TIME) 121 else 601, shouldRepeatOptions = false)
        val extra = rememberPickerState(if (kind == Score.Kind.TIME) 60 else 301, shouldRepeatOptions = kind == Score.Kind.TIME)
        var focused by remember { mutableIntStateOf(0) }
        val first = main.selectedOptionIndex
        val second = extra.selectedOptionIndex
        val score = when (kind) {
            Score.Kind.TIME -> Score.time(first * 60 + second)
            Score.Kind.ROUNDS -> Score.rounds(first, second)
            Score.Kind.REPS -> Score.reps(first)
        }
        val next = Score.Kind.entries[(kind.ordinal + 1) % Score.Kind.entries.size]
        AddScreen(score.value + score.extraReps > 0, {
            model.add(BenchmarkEntry(benchmarkId = benchmark.id, score = score, day = Day.now()))
            close()
        }, {
            CompactButton({ kind = next }, Modifier.padding(horizontal = 24.dp), colors = ButtonDefaults.filledTonalButtonColors()) {
                Text("${benchmark.name}: ${kind.name.lowercase()}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }) {
            PickerGroup(autoCenter = false) {
                PickerGroupItem(main, selected = focused == 0, onSelected = { focused = 0 }, contentDescription = { "$first ${if (kind == Score.Kind.TIME) "minutes" else kind.name.lowercase()}" },
                    modifier = Modifier.width(72.dp).height(68.dp)) { index, selected -> PickerText("$index", selected) }
                if (kind != Score.Kind.REPS) {
                    Text(if (kind == Score.Kind.TIME) ":" else "+", style = MaterialTheme.typography.displaySmall)
                    PickerGroupItem(extra, selected = focused == 1, onSelected = { focused = 1 }, contentDescription = { "$second ${if (kind == Score.Kind.TIME) "seconds" else "extra reps"}" },
                        modifier = Modifier.width(72.dp).height(68.dp)) { index, selected ->
                        PickerText(if (kind == Score.Kind.TIME) "%02d".format(index) else "$index", selected)
                    }
                }
            }
        }
    }
}
