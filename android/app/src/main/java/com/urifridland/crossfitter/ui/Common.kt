package com.urifridland.crossfitter.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.core.Day
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun dateText(day: Day?): String = day?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: "No date"

fun timeText(instant: Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

fun relativeName(day: Day): String = when (day) {
    Day.now() -> "Today"
    Day.now().plusDays(1) -> "Tomorrow"
    Day.now().minusDays(1) -> "Yesterday"
    else -> day.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMM")))
}

/** A full screen above the tabs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Overlay(
    title: String, close: () -> Unit, isBack: Boolean = false, actions: @Composable RowScope.() -> Unit = {}, content: @Composable (PaddingValues) -> Unit,
) {
    BackHandler(onBack = close)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(close) {
                        if (isBack) Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") else Icon(Icons.Default.Close, "Cancel")
                    }
                },
                actions = actions)
        },
        content = content)
}

@Composable
fun Section(title: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        if (title != null) SectionTitle(title)
        Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth(), content = content)
        if (footer != null) {
            Text(footer, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionTitle(title: String) =
    Text(title, Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A row with a label on the left and anything on the right. */
@Composable
fun LabeledRow(label: String, onClick: (() -> Unit)? = null, color: Color = Color.Unspecified, content: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = color)
        content()
    }
}

@Composable
fun ValueRow(label: String, value: String, onClick: (() -> Unit)? = null) =
    LabeledRow(label, onClick) { Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant) }

@Composable
fun ActionRow(label: String, isDestructive: Boolean = false, onClick: () -> Unit) =
    LabeledRow(label, onClick, if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)

@Composable
fun BestRow(value: String) =
    LabeledRow("Best") { Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }

@Composable
fun IconText(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Text(text, color = color)
    }
}

@Composable
fun ProblemText(text: String) = IconText(Icons.Default.Warning, text, MaterialTheme.colorScheme.error)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Choice(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, select: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                option == selected, { select(option) }, SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {}, contentPadding = PaddingValues(horizontal = 2.dp)) { Text(label(option), maxLines = 1) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPicker(selected: Day, range: ClosedRange<Day>, close: () -> Unit, pick: (Day) -> Unit) {
    fun millis(day: Day) = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    val state = rememberDatePickerState(
        millis(selected), yearRange = range.start.year..range.endInclusive.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = day(utcTimeMillis) in range
        })
    DatePickerDialog(
        onDismissRequest = close,
        confirmButton = { TextButton({ state.selectedDateMillis?.let { pick(day(it)) }; close() }) { Text("OK") } },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    ) { DatePicker(state) }
}
