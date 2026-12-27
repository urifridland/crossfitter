package com.urifridland.crossfitter.ui

import android.text.format.DateFormat
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.core.Day
import com.urifridland.crossfitter.core.NoteImporter
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsView(model: AppModel, open: (Screen) -> Unit) {
    var isPickingTime by remember { mutableStateOf(false) }
    if (isPickingTime) ReminderTimePicker(model) { isPickingTime = false }

    Scaffold(topBar = { TopAppBar({ Text("Settings") }) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Section(footer = "Highlights your group in each workout.") {
                ValueRow("Started CrossFit", model.crossfitStart?.let(::dateText) ?: "Not set") { open(Screen.EXPERIENCE) }
            }
            Section("Records") {
                ActionRow("Import from a note") { open(Screen.IMPORT) }
                ValueRow("Lift results", model.book.lifts.size.toString())
                ValueRow("Benchmark results", model.book.benchmarks.size.toString())
            }
            BackupSection(model)
            Section("Arbox", "Uses the same private service as the Arbox app, so it may stop working if Arbox changes it.") {
                if (model.isSignedIn) {
                    model.lastRefresh?.let { ValueRow("Updated", timeText(it)) }
                    ActionRow("Sign out", isDestructive = true) { model.signOut() }
                } else {
                    ActionRow("Sign in") { open(Screen.SIGN_IN) }
                }
            }
            if (model.trackNames.isNotEmpty()) {
                Section("Class types", "Hidden types are left out of your workouts, your watch and your reminders.") {
                    model.trackNames.forEach { name ->
                        LabeledRow(name) { Switch(model.isTrackVisible(name), { model.setTrack(name, it) }) }
                    }
                }
            }
            Section(
                "Test day reminders",
                "Sent when you're signed up for a class in Arbox, the workout tests a rep max or a benchmark, and you haven't logged it. If your class ends later than this time, the reminder comes 15 minutes after it.",
            ) {
                val time = LocalTime.of(model.reminderMinutes / 60, model.reminderMinutes % 60)
                ValueRow("Remind me at", time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) { isPickingTime = true }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePicker(model: AppModel, close: () -> Unit) {
    val state = rememberTimePickerState(model.reminderMinutes / 60, model.reminderMinutes % 60, DateFormat.is24HourFormat(LocalContext.current))
    TimePickerDialog(
        onDismissRequest = close,
        title = { Text("Remind me at") },
        confirmButton = { TextButton({ model.reminderMinutes = state.hour * 60 + state.minute; close() }) { Text("OK") } },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    ) { TimePicker(state) }
}

@Composable
private fun BackupSection(model: AppModel) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    fun link(action: suspend () -> Unit) {
        error = null
        scope.launch {
            try {
                action()
            } catch (e: SerializationException) {
                Log.e("Backup", "The chosen file is not a backup", e)
                error = "This is not a Crossfitter file."
            } catch (e: IOException) {
                Log.e("Backup", "Linking the chosen file failed", e)
                error = e.message
            } catch (e: SecurityException) {
                Log.e("Backup", "The app that stores the chosen file does not allow lasting access to it", e)
                error = "That place doesn't let other apps keep a file up to date. Choose another one."
            }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) link { model.linkBackup(uri) }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) link { model.openBackup(uri) }
    }
    val name = model.backupName
    Section(
        "Storage",
        if (name == null) "Keep your results in a file in Google Drive or on this phone. The app updates it after every change. Opening an existing file, also one from the iPhone app, adds its results to this phone."
        else "Updated after every change to your results. Edits made to the file elsewhere are replaced.",
    ) {
        if (name != null) {
            ValueRow("File", name)
            model.lastBackup?.let { ValueRow("Saved", timeText(it)) }
            ActionRow("Stop saving to this file", isDestructive = true) { model.unlinkBackup() }
        } else {
            ActionRow("Create a file") { create.launch("Crossfitter.json") }
            ActionRow("Open an existing file") { openFile.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        }
        (error ?: model.backupProblem)?.let { ProblemText(it) }
    }
}

@Composable
fun SignInView(model: AppModel, close: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    val password = remember { TextFieldState() }
    var error by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun signIn() {
        isWorking = true
        error = null
        scope.launch {
            try {
                model.signIn(email.trim(), password.text.toString())
                close()
            } catch (e: IOException) {
                Log.e("SignIn", "Signing in to Arbox failed", e)
                error = e.message
            } finally {
                isWorking = false
            }
        }
    }

    Overlay("Arbox", close, actions = {
        if (isWorking) CircularProgressIndicator(Modifier.padding(end = 16.dp).size(24.dp))
        else TextButton(::signIn, enabled = email.isNotBlank() && password.text.isNotEmpty()) { Text("Sign in") }
    }) { padding ->
        Column(Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section(footer = "Sent only to Arbox. Your password is not stored on this phone.") {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
                        label = { Text("Email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false))
                    OutlinedSecureTextField(password, Modifier.fillMaxWidth().semantics { contentType = ContentType.Password }, label = { Text("Password") })
                }
            }
            error?.let { ProblemText(it) }
        }
    }
}

@Composable
fun ExperienceView(model: AppModel, close: () -> Unit) {
    var day by rememberSaveable { mutableStateOf(model.crossfitStart ?: Day.now()) }
    var isPicking by rememberSaveable { mutableStateOf(model.crossfitStart == null) }
    if (isPicking) DayPicker(day, Day.of(2000, 1, 1)..Day.now(), { isPicking = false }) { day = it }
    Overlay("Started CrossFit", close, actions = { TextButton({ model.crossfitStart = day; close() }) { Text("Save") } }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            Section(footer = "Your group in each workout is picked from this date, using the months or years your coach writes next to it.") {
                ValueRow("Started", dateText(day)) { isPicking = true }
                if (model.crossfitStart != null) ActionRow("Remove date", isDestructive = true) { model.crossfitStart = null; close() }
            }
        }
    }
}

@Composable
fun ImportView(model: AppModel, close: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var added by rememberSaveable { mutableStateOf<Int?>(null) }
    val result = remember(text) { NoteImporter.parse(text) }
    val found = result.book.lifts.size + result.book.benchmarks.size
    Overlay("Import", close, isBack = true) { padding ->
        Column(Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section(footer = "Paste your whole PR note. Results you already have are not added twice.") {
                OutlinedTextField(text, { text = it; added = null }, Modifier.fillMaxWidth().height(220.dp).padding(16.dp), label = { Text("PR note") },
                    textStyle = MaterialTheme.typography.bodySmall, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
            }
            val count = added
            if (count != null) {
                IconText(Icons.Default.CheckCircle, "Added $count results", success)
            } else if (found > 0) {
                Section {
                    ValueRow("Lift results", result.book.lifts.size.toString())
                    ValueRow("Benchmark results", result.book.benchmarks.size.toString())
                    ActionRow("Import $found results") { added = model.importBook(result.book) }
                }
            }
            if (result.skipped.isNotEmpty()) Section("Skipped lines") {
                result.skipped.forEach {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.Start) {
                        Text(it.line, style = MaterialTheme.typography.bodyMedium)
                        Text(it.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
