package com.urifridland.crossfitter.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.urifridland.crossfitter.AppModel
import com.urifridland.crossfitter.EntryForm
import com.urifridland.crossfitter.core.Benchmark
import com.urifridland.crossfitter.core.Score
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenchmarksView(model: AppModel) {
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    detail?.let { return BenchmarkDetail(model, Benchmark.find(it)!!) { detail = null } }

    val recorded = model.book.benchmarks.map { it.benchmarkId }.toSet()
    Scaffold(topBar = { TopAppBar({ Text("Benchmarks") }) }) { padding ->
        LazyColumn(Modifier.padding(padding), list, PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item { SearchField(search) { search = it } }
            Benchmark.Category.entries.forEach { category ->
                // Recorded workouts first, catalog order otherwise.
                val matches = Benchmark.all.filter { it.category == category && it.name.contains(search, ignoreCase = true) }.sortedBy { it.id !in recorded }
                if (matches.isNotEmpty()) item(category) {
                    Section(category.title) {
                        matches.forEach { benchmark ->
                            LabeledRow(benchmark.name, { detail = benchmark.id }) {
                                model.book.bestBenchmark(benchmark.id)?.let {
                                    Text(it.score.formatted, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenchmarkDetail(model: AppModel, benchmark: Benchmark, close: () -> Unit) {
    val history = model.book.benchmarkHistory(benchmark.id)
    val best = model.book.bestBenchmark(benchmark.id)
    Overlay(benchmark.name, close, isBack = true, actions = {
        IconButton({ model.form = EntryForm.newBenchmark(benchmark.id) }) { Icon(Icons.Default.Add, "Add result") }
    }) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                if (benchmark.details.isNotEmpty()) Section("Workout") { Text(benchmark.details, Modifier.padding(16.dp)) }
                if (best != null) Section {
                    BestRow(best.score.formatted)
                    // Times and rep counts can't share an axis, so only results scored like the best one are plotted.
                    val points = history.filter { it.score.kind == best.score.kind }
                        .mapNotNull { entry -> entry.day?.let { ProgressPoint(it, entry.score.value.toDouble()) } }
                    if (points.size > 1) ProgressChart(points) {
                        if (best.score.kind == Score.Kind.TIME) Score.clock(it.roundToInt()) else it.roundToInt().toString()
                    }
                }
                Section("History") {
                    if (history.isEmpty()) LabeledRow("No results yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    history.forEach {
                        HistoryRow(it.score.formatted, it.day, it.note, it.id == best?.id) { model.form = EntryForm.Benchmark(it, isNew = false) }
                    }
                }
            }
        }
    }
}
