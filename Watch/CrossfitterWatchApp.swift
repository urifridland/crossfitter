import CrossfitterCore
import SwiftUI

@main
struct CrossfitterWatchApp: App {
    @State private var model = WatchModel.shared

    var body: some Scene {
        WindowGroup {
            NavigationStack {
                List {
                    NavigationLink { WatchWorkoutView() } label: { Label("Workout", systemImage: "calendar") }
                    NavigationLink { WatchLiftsView() } label: { Label("Lifts", systemImage: "dumbbell.fill") }
                    NavigationLink { WatchBenchmarksView() } label: { Label("Benchmarks", systemImage: "stopwatch.fill") }
                    if model.book.isEmpty {
                        Text("Open Crossfitter on your iPhone to sync your PRs.").font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .navigationTitle("Crossfitter")
            }
            .environment(model)
            .tint(.orange)
        }
    }
}
