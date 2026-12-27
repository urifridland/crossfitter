package com.urifridland.crossfitter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.R
import com.urifridland.crossfitter.core.Day
import java.time.format.DateTimeFormatter

class ProgressPoint(val day: Day, val value: Double)

/** A line through the results, oldest to newest. */
@Composable
fun ProgressChart(points: List<ProgressPoint>, label: (Double) -> String) {
    val sorted = points.sortedBy { it.day }
    val low = points.minOf { it.value }
    val high = points.maxOf { it.value }
    val first = sorted.first().day
    val days = (sorted.last().day.toEpochDay() - first.toEpochDay()).coerceAtLeast(1)
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val month = DateTimeFormatter.ofPattern("MMM yy")
    val summary = "Chart from ${label(sorted.first().value)} on ${dateText(first)} to ${label(sorted.last().value)} on ${dateText(sorted.last().day)}"

    Canvas(Modifier.fillMaxWidth().height(200.dp).padding(16.dp).semantics { contentDescription = summary }) {
        val levels = if (low == high) listOf(low) else listOf(low, (low + high) / 2, high)
        val labels = levels.map { it to measurer.measure(label(it), style) }
        val textHeight = labels.first().second.size.height
        val right = size.width - labels.maxOf { it.second.size.width } - 8.dp.toPx()
        val top = textHeight / 2f
        val bottom = size.height - textHeight * 1.8f
        val inset = 5.dp.toPx()
        fun y(value: Double) = if (low == high) (top + bottom) / 2 else (bottom - (value - low) / (high - low) * (bottom - top)).toFloat()
        fun at(point: ProgressPoint) =
            Offset(inset + (point.day.toEpochDay() - first.toEpochDay()) / days.toFloat() * (right - 2 * inset), y(point.value))
        for ((value, text) in labels) {
            drawLine(gridColor, Offset(0f, y(value)), Offset(right, y(value)), 1.dp.toPx())
            drawText(text, topLeft = Offset(right + 8.dp.toPx(), y(value) - textHeight / 2f))
        }
        val end = measurer.measure(sorted.last().day.format(month), style)
        drawText(measurer.measure(first.format(month), style), topLeft = Offset(0f, size.height - textHeight))
        drawText(end, topLeft = Offset(right - end.size.width, size.height - textHeight))
        for ((a, b) in sorted.zipWithNext()) drawLine(lineColor, at(a), at(b), 2.5.dp.toPx(), StrokeCap.Round)
        sorted.forEach { drawCircle(lineColor, 4.dp.toPx(), at(it)) }
    }
}

@Composable
fun HistoryRow(title: String, day: Day?, note: String, isBest: Boolean, edit: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Edit", onClick = edit).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (isBest) Icon(painterResource(R.drawable.ic_trophy), "Personal record", Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
            Text(dateText(day), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        }
        if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SearchField(text: String, change: (String) -> Unit) {
    OutlinedTextField(
        text, change, Modifier.fillMaxWidth().padding(vertical = 4.dp), placeholder = { Text("Search") }, singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (text.isNotEmpty()) IconButton({ change("") }) { Icon(Icons.Default.Close, "Clear search") } },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search))
}
