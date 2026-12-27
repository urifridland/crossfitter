package com.urifridland.crossfitter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.EntryForm
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.GroupMatch
import com.urifridland.crossfitter.core.RecordBook
import com.urifridland.crossfitter.core.WorkoutLine
import com.urifridland.crossfitter.core.WorkoutPart
import com.urifridland.crossfitter.core.kgText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutView(model: AppModel, open: (Screen) -> Unit) {
    var day by rememberSaveable { mutableStateOf(Day.now()) }
    var isPicking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val range = Day.now().minusDays(AppModel.HISTORY_DAYS)..Day.now().plusDays(AppModel.DAYS_AHEAD)
    if (isPicking) DayPicker(day, range, { isPicking = false }) { day = it }

    Scaffold(topBar = {
        TopAppBar({ Text(relativeName(day), maxLines = 1) }, actions = {
            IconButton({ isPicking = true }) { Icon(Icons.Default.DateRange, "Choose a day") }
            IconButton({ day = day.minusDays(1) }, enabled = day > range.start) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day") }
            IconButton({ day = day.plusDays(1) }, enabled = day < range.endInclusive) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day") }
        })
    }) { padding ->
        PullToRefreshBox(model.isRefreshing, { scope.launch { model.refreshWorkouts() } }, Modifier.padding(padding).fillMaxSize()) {
            key(day) { DayList(model, day, open) }
        }
    }
}

@Composable
private fun DayList(model: AppModel, day: Day, open: (Screen) -> Unit) {
    val tracks = model.tracks(day)
    val start = model.crossfitStart
    val parts = remember(tracks, start, day) { tracks.map { track -> track to WorkoutPart.of(track, start, day) } }
    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState(), PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        if (model.duePrompts.isNotEmpty()) item {
            Section("Log your result") {
                model.duePrompts.forEach { prompt ->
                    LabeledRow("${prompt.title}\n${relativeName(prompt.day)}", { model.form = EntryForm.of(prompt) }) {
                        TextButton({ model.dismiss(prompt) }) { Text("Skip") }
                    }
                }
            }
        }
        model.refreshError?.let { item { ProblemText(it) } }
        if (!model.isSignedIn) item {
            Section(footer = "See your gym's workouts with every percentage turned into kilos from your PRs.") {
                ActionRow("Sign in to Arbox") { open(Screen.SIGN_IN) }
            }
        }
        items(model.bookings(day)) { IconText(Icons.Default.CheckCircle, "Signed up: ${it.name}, ${it.timeText}", success) }
        if (start == null && tracks.isNotEmpty()) item {
            Section { ActionRow("Set when you started CrossFit to see your group") { open(Screen.EXPERIENCE) } }
        }
        parts.forEach { (track, trackParts) ->
            items(trackParts) { part ->
                PartSection(part, track.category.takeIf { tracks.size > 1 && part == trackParts.first() }, model.book)
            }
        }
        if (model.isSignedIn && tracks.isEmpty() && model.refreshError == null) item {
            Column(Modifier.fillMaxWidth().padding(top = 96.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Text(if (model.isRefreshing) "Loading workouts" else "No workout posted", style = MaterialTheme.typography.titleLarge)
                if (!model.isRefreshing) {
                    Text(if (day < Day.now()) "Nothing was posted for this day." else "Coaches usually post a few days ahead. Pull down to check again.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun PartSection(part: WorkoutPart, category: String?, book: RecordBook) {
    val body = MaterialTheme.typography.bodyLarge
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text(part.title, Modifier.weight(1f), part.kind.color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (category != null) Text(category, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        SelectionContainer {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                    .padding(12.dp).height(IntrinsicSize.Min),
            ) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(part.kind.color, CircleShape))
                Column(Modifier.padding(start = 12.dp), Arrangement.spacedBy(8.dp)) {
                    part.headline?.let { LineView(it, book, MaterialTheme.typography.titleMedium) }
                    part.lines.forEach { LineView(it, book, body) }
                    if (part.notes.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Notes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        part.notes.forEach { LineView(it, book, MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LineView(line: WorkoutLine, book: RecordBook, style: TextStyle) {
    if (line.isBlank) return Spacer(Modifier.height(4.dp))
    val isMine = line.group == GroupMatch.MINE
    val highlight = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)).padding(10.dp)
        .semantics { stateDescription = "Your group" }
    Column(Modifier.fillMaxWidth().then(if (isMine) highlight else Modifier), Arrangement.spacedBy(6.dp)) {
        Text(line.text, style = style, fontWeight = if (isMine) FontWeight.SemiBold else null,
            color = if (line.group == GroupMatch.OTHER) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        line.targets.forEach { Load(it.loadText(book), it.basisText(book)) }
        line.sets.forEach { target ->
            val reference = target.reference(book)
            if (reference == null) Load(null, target.missingText) else Load(
                reference.entry.kg.kgText,
                (reference.missing?.let { "No $it yet. " } ?: "") + "Your ${reference.label}" + (reference.entry.day?.let { ", ${dateText(it)}" } ?: ""))
        }
    }
}

@Composable
private fun Load(kg: String?, basis: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        if (kg != null) Text(kg, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(basis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
