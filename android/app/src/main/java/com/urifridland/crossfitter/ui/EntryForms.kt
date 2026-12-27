package com.urifridland.crossfitter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.EntryForm
import com.urifridland.crossfitter.core.Benchmark
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.Lift
import com.urifridland.crossfitter.core.Score
import com.urifridland.crossfitter.core.kgText
import com.urifridland.crossfitter.core.short

@Composable
fun LiftForm(model: AppModel, form: EntryForm.Lift) {
    val entry = form.entry
    var reps by rememberSaveable { mutableIntStateOf(entry.reps) }
    var weight by rememberSaveable { mutableStateOf(if (entry.kg > 0) entry.kg.short() else "") }
    var day by rememberSaveable { mutableStateOf(entry.day) }
    var note by rememberSaveable { mutableStateOf(entry.note) }
    val kg = weight.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it < 1000 }

    FormScreen(model, Lift.nameOf(entry.liftId), form.isNew, entry.id, kg?.let { { model.save(entry.copy(reps = reps, kg = it, day = day, note = note)) } }) {
        Section {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                Choice(Lift.trackedReps, reps, { "${it}RM" }) { reps = it }
                NumberField("Weight (kg)", weight, KeyboardType.Decimal, isFocused = form.isNew) { weight = it }
            }
            model.book.bestLift(entry.liftId, reps)?.takeIf { it.id != entry.id }?.let { ValueRow("Current ${reps}RM", it.kg.kgText) }
        }
        DayAndNote(day, note, { day = it }, { note = it })
    }
}

@Composable
fun BenchmarkForm(model: AppModel, form: EntryForm.Benchmark) {
    val entry = form.entry
    val old = entry.score
    var kind by rememberSaveable { mutableStateOf(old.kind) }
    var main by rememberSaveable { mutableStateOf(if (form.isNew) "" else (if (old.kind == Score.Kind.TIME) old.value / 60 else old.value).toString()) }
    var extra by rememberSaveable { mutableStateOf(if (form.isNew) "" else (if (old.kind == Score.Kind.TIME) old.value % 60 else old.extraReps).toString()) }
    var day by rememberSaveable { mutableStateOf(entry.day) }
    var note by rememberSaveable { mutableStateOf(entry.note) }

    fun score(): Score? {
        val first = main.toIntOrNull()?.takeIf { it in 0..99_999 } ?: return null
        val second = (if (extra.isEmpty()) 0 else extra.toIntOrNull())?.takeIf { it in 0..99_999 }
        return when (kind) {
            Score.Kind.TIME -> if (second != null && second < 60 && first + second > 0) Score.time(first * 60 + second) else null
            Score.Kind.ROUNDS -> if (second != null && first + second > 0) Score.rounds(first, second) else null
            Score.Kind.REPS -> if (first > 0) Score.reps(first) else null
        }
    }

    val save = score()?.let { { model.save(entry.copy(score = it, day = day, note = note)) } }
    FormScreen(model, Benchmark.find(entry.benchmarkId)?.name ?: entry.benchmarkId, form.isNew, entry.id, save) {
        Section {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                Choice(Score.Kind.entries, kind, { it.name.lowercase().replaceFirstChar(Char::uppercaseChar) }) { kind = it }
                val (first, second) = when (kind) {
                    Score.Kind.TIME -> "Minutes" to "Seconds"
                    Score.Kind.ROUNDS -> "Full rounds" to "Extra reps"
                    Score.Kind.REPS -> "Reps" to null
                }
                NumberField(first, main, isFocused = form.isNew) { main = it }
                if (second != null) NumberField(second, extra) { extra = it }
            }
        }
        DayAndNote(day, note, { day = it }, { note = it })
    }
}

@Composable
private fun NumberField(label: String, value: String, type: KeyboardType = KeyboardType.Number, isFocused: Boolean = false, change: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    OutlinedTextField(value, change, Modifier.fillMaxWidth().focusRequester(focus), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type))
    if (isFocused) LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun DayAndNote(day: Day?, note: String, setDay: (Day?) -> Unit, setNote: (String) -> Unit) {
    var isPicking by remember { mutableStateOf(false) }
    if (isPicking) DayPicker(day ?: Day.now(), Day.of(2000, 1, 1)..Day.now(), { isPicking = false }, setDay)
    Section {
        LabeledRow("Date known") { Switch(day != null, { setDay(if (it) Day.now() else null) }) }
        if (day != null) ValueRow("Date", dateText(day)) { isPicking = true }
        OutlinedTextField(note, setNote, Modifier.fillMaxWidth().padding(16.dp), label = { Text("Notes, e.g. RX or load") })
    }
}

/** [save] is null while the input is incomplete. */
@Composable
private fun FormScreen(model: AppModel, title: String, isNew: Boolean, id: String, save: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val close = { model.form = null }
    Overlay(title, close, actions = { TextButton({ save!!(); close() }, enabled = save != null) { Text("Save") } }) { padding ->
        Column(Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            content()
            if (!isNew) Section { ActionRow("Delete result", isDestructive = true) { model.delete(id); close() } }
        }
    }
}
