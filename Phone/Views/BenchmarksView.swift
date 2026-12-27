import CrossfitterCore
import SwiftUI

struct BenchmarksView: View {
    @Environment(AppModel.self) private var model
    @State private var search = ""

    var body: some View {
        NavigationStack {
            List {
                ForEach(Benchmark.Category.allCases, id: \.self) { category in
                    let items = benchmarks(in: category)
                    if !items.isEmpty {
                        Section(category.rawValue) {
                            ForEach(items) { benchmark in
                                NavigationLink(value: benchmark.id) {
                                    LabeledContent(benchmark.name) {
                                        if let best = model.book.best(benchmark: benchmark.id) {
                                            Text(best.score.formatted).font(.headline.monospacedDigit()).foregroundStyle(.tint)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Benchmarks")
            .searchable(text: $search)
            .navigationDestination(for: String.self) { BenchmarkDetail(benchmark: Benchmark.find($0)!) }
        }
    }

    /// Recorded workouts first, catalog order otherwise.
    private func benchmarks(in category: Benchmark.Category) -> [Benchmark] {
        let recorded = Set(model.book.benchmarks.map(\.benchmarkID))
        let matches = Benchmark.all.filter { $0.category == category && (search.isEmpty || $0.name.localizedCaseInsensitiveContains(search)) }
        return matches.filter { recorded.contains($0.id) } + matches.filter { !recorded.contains($0.id) }
    }
}

struct BenchmarkDetail: View {
    let benchmark: Benchmark
    @Environment(AppModel.self) private var model

    var body: some View {
        let history = model.book.history(benchmark: benchmark.id)
        let best = model.book.best(benchmark: benchmark.id)
        List {
            if !benchmark.details.isEmpty { Section("Workout") { Text(benchmark.details) } }
            if let best {
                Section {
                    LabeledContent("Best") { Text(best.score.formatted).font(.title2.bold()).foregroundStyle(.tint) }
                    // Times and rep counts can't share an axis, so only results scored like the best one are plotted.
                    let points = history.filter { $0.score.kind == best.score.kind }.compactMap { entry in
                        entry.day.map { ProgressPoint(id: entry.id, date: $0.date, value: Double(entry.score.value)) }
                    }
                    if points.count > 1 {
                        ProgressChart(points: points) { value in
                            best.score.kind == .time ? Score.clock(Int(value)) : value.formatted()
                        }
                    }
                }
            }
            Section("History") {
                if history.isEmpty { Text("No results yet").foregroundStyle(.secondary) }
                ForEach(history) { entry in
                    HistoryRow(title: entry.score.formatted, day: entry.day, note: entry.note, isBest: entry.id == best?.id) {
                        model.form = .benchmark(entry, isNew: false)
                    }
                }
                .onDelete { offsets in offsets.map { history[$0].id }.forEach(model.delete) }
            }
        }
        .navigationTitle(benchmark.name)
        .toolbar {
            Button("Add result", systemImage: "plus") { model.form = .newBenchmark(benchmark.id) }
        }
    }
}
