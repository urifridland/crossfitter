package com.urifridland.crossfitter.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.EntryForm
import com.urifridland.crossfitter.core.Lift
import com.urifridland.crossfitter.core.RecordBook
import com.urifridland.crossfitter.core.kgText
import com.urifridland.crossfitter.core.short

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiftsView(model: AppModel) {
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    detail?.let { return LiftDetail(model, Lift.find(it)!!) { detail = null } }

    val recordedIds = model.book.lifts.map { it.liftId }.toSet()
    val (recorded, others) = Lift.all.filter { it.name.contains(search, ignoreCase = true) }.partition { it.id in recordedIds }
    Scaffold(topBar = { TopAppBar({ Text("Lifts") }) }) { padding ->
        LazyColumn(Modifier.padding(padding), list, PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item { SearchField(search) { search = it } }
            items(recorded, { it.id }) { lift -> LiftCard(lift, model.book) { detail = lift.id } }
            if (others.isNotEmpty()) item {
                Section("Not recorded yet") { others.forEach { lift -> LabeledRow(lift.name, { detail = lift.id }) } }
            }
        }
    }
}

@Composable
private fun LiftCard(lift: Lift, book: RecordBook, open: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = open), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Text(lift.name, Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Lift.trackedReps.forEach { reps ->
                val best = book.bestLift(lift.id, reps)
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${reps}RM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(best?.kg?.short() ?: "–", maxLines = 1, fontWeight = if (best == null) null else FontWeight.SemiBold,
                        color = if (best == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun LiftDetail(model: AppModel, lift: Lift, close: () -> Unit) {
    var reps by rememberSaveable { mutableIntStateOf(Lift.trackedReps.firstOrNull { model.book.bestLift(lift.id, it) != null } ?: 1) }
    val history = model.book.liftHistory(lift.id, reps)
    val best = model.book.bestLift(lift.id, reps)
    Overlay(lift.name, close, isBack = true, actions = {
        IconButton({ model.form = EntryForm.newLift(lift.id, reps) }) { Icon(Icons.Default.Add, "Add result") }
    }) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                Choice(Lift.trackedReps, reps, { "${it}RM" }) { reps = it }
                if (best != null) Section {
                    BestRow(best.kg.kgText)
                    val points = history.mapNotNull { entry -> entry.day?.let { ProgressPoint(it, entry.kg) } }
                    if (points.size > 1) ProgressChart(points) { it.kgText }
                }
                Section("History") {
                    if (history.isEmpty()) LabeledRow("No ${reps}RM recorded", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    history.forEach { HistoryRow(it.kg.kgText, it.day, it.note, it.id == best?.id) { model.form = EntryForm.Lift(it, isNew = false) } }
                }
            }
        }
    }
}
