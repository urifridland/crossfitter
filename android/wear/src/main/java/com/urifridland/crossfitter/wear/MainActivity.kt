package com.urifridland.crossfitter.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.urifridland.crossfitter.core.Benchmark
import com.urifridland.crossfitter.core.Lift

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WatchRoot((application as WatchApp).model) }
    }
}

private val colors = ColorScheme(
    primary = Color(0xFFFF9F2E), primaryDim = Color(0xFFE58A1C), onPrimary = Color(0xFF331400),
    primaryContainer = Color(0xFF4A2A08), onPrimaryContainer = Color(0xFFFFDDBF),
)

@Composable
private fun WatchRoot(model: WatchModel) = MaterialTheme(colors) {
    val navigation = rememberSwipeDismissableNavController()
    val open: (String) -> Unit = { navigation.navigate(it) }
    val close: () -> Unit = { navigation.popBackStack() }
    AppScaffold {
        SwipeDismissableNavHost(navigation, "menu") {
            composable("menu") { Menu(model, open) }
            composable("workout") { WorkoutScreen(model) }
            composable("lifts") { LiftsScreen(model, open) }
            composable("lift/{id}") { LiftScreen(model, Lift.find(it.arguments!!.getString("id")!!)!!, open) }
            composable("lift/{id}/{reps}") {
                AddLift(model, Lift.find(it.arguments!!.getString("id")!!)!!, it.arguments!!.getString("reps")!!.toInt(), close)
            }
            composable("benchmarks") { BenchmarksScreen(model, open) }
            composable("benchmark/{id}") { BenchmarkScreen(model, Benchmark.find(it.arguments!!.getString("id")!!)!!, open) }
            composable("benchmark/{id}/add") { AddBenchmark(model, Benchmark.find(it.arguments!!.getString("id")!!)!!, close) }
        }
    }
}
