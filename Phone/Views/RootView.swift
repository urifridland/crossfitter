import CrossfitterCore
import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        TabView {
            Tab("Workout", systemImage: "calendar") { WorkoutView() }
            Tab("Lifts", systemImage: "dumbbell.fill") { LiftsView() }
            Tab("Benchmarks", systemImage: "stopwatch.fill") { BenchmarksView() }
            Tab("Settings", systemImage: "gearshape.fill") { SettingsView() }
        }
        .safeAreaInset(edge: .top) {
            if let problem = model.storageProblem {
                Label(problem, systemImage: "exclamationmark.triangle.fill")
                    .font(.footnote)
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(.red.opacity(0.2))
            }
        }
        .sheet(item: $model.form) { form in
            switch form {
            case let .lift(entry, isNew): LiftForm(entry: entry, isNew: isNew)
            case let .benchmark(entry, isNew): BenchmarkForm(entry: entry, isNew: isNew)
            }
        }
    }
}

extension Day {
    var relativeName: String {
        if self == .today { return "Today" }
        if self == Day.today.adding(days: 1) { return "Tomorrow" }
        if self == Day.today.adding(days: -1) { return "Yesterday" }
        return date.formatted(.dateTime.weekday(.wide).day().month())
    }
}

func dateText(_ day: Day?) -> String {
    day?.date.formatted(date: .abbreviated, time: .omitted) ?? "No date"
}
