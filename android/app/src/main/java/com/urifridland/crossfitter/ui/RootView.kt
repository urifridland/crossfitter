package com.urifridland.crossfitter.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.EntryForm
import com.urifridland.crossfitter.R

enum class Screen { SIGN_IN, EXPERIENCE, IMPORT }

private enum class Tab(val title: String) {
    WORKOUT("Workout"), LIFTS("Lifts"), BENCHMARKS("Benchmarks"), SETTINGS("Settings");

    val icon: Painter
        @Composable get() = when (this) {
            WORKOUT -> rememberVectorPainter(Icons.Default.DateRange)
            LIFTS -> painterResource(R.drawable.ic_dumbbell)
            BENCHMARKS -> painterResource(R.drawable.ic_timer)
            SETTINGS -> rememberVectorPainter(Icons.Default.Settings)
        }
}

@Composable
fun RootView(model: AppModel) {
    var screen by rememberSaveable { mutableStateOf<Screen?>(null) }
    val states = rememberSaveableStateHolder()
    val form = model.form
    val close = { screen = null }

    AskForNotifications(model.isSignedIn)
    when {
        form is EntryForm.Lift -> LiftForm(model, form)
        form is EntryForm.Benchmark -> BenchmarkForm(model, form)
        screen == Screen.SIGN_IN -> SignInView(model, close)
        screen == Screen.EXPERIENCE -> ExperienceView(model, close)
        screen == Screen.IMPORT -> ImportView(model, close)
        else -> states.SaveableStateProvider("tabs") { Tabs(model) { screen = it } }
    }
}

@Composable
private fun AskForNotifications(isSignedIn: Boolean) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(isSignedIn) {
        if (isSignedIn && Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
private fun Tabs(model: AppModel, open: (Screen) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.WORKOUT) }
    val states = rememberSaveableStateHolder()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(it == tab, { tab = it }, icon = { Icon(it.icon, null) }, label = { Text(it.title, maxLines = 1) })
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding)) {
            model.storageProblem?.let {
                Text(it, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).statusBarsPadding().padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer)
            }
            states.SaveableStateProvider(tab) {
                when (tab) {
                    Tab.WORKOUT -> WorkoutView(model, open)
                    Tab.LIFTS -> LiftsView(model)
                    Tab.BENCHMARKS -> BenchmarksView(model)
                    Tab.SETTINGS -> SettingsView(model, open)
                }
            }
        }
    }
}
