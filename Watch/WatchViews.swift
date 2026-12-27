import CrossfitterCore
import SwiftUI

struct WatchWorkoutView: View {
    @Environment(WatchModel.self) private var model
    @State private var day = Day.today

    var body: some View {
        let tracks = model.tracks(on: day)
        List {
            if tracks.isEmpty { Text("No workout synced for this day.").foregroundStyle(.secondary) }
            ForEach(tracks, id: \.self) { track in
                ForEach(WorkoutPart.parts(of: track, start: model.crossfitStart, on: day)) { part in
                    Section(part.title) {
                        VStack(alignment: .leading, spacing: 4) {
                            if let headline = part.headline { WatchLineView(line: headline, font: .headline) }
                            ForEach((part.lines + part.notes).filter { !$0.isBlank && $0.group != .other }) { WatchLineView(line: $0) }
                        }
                    }
                }
            }
            if day < Day.today.adding(days: 6) {
                Button("Next day", systemImage: "chevron.right") { day = day.adding(days: 1) }
            }
            if day > .today {
                Button("Previous day", systemImage: "chevron.left") { day = day.adding(days: -1) }
            }
        }
        .navigationTitle(day == .today ? "Today" : day.date.formatted(.dateTime.weekday().day()))
    }
}

private struct WatchLineView: View {
    let line: WorkoutLine
    var font = Font.footnote
    @Environment(WatchModel.self) private var model

    var body: some View {
        Text(line.text).font(font)
        ForEach(line.targets, id: \.self) { target in
            if let load = target.loadText(with: model.book) {
                Text(load).font(.headline).foregroundStyle(.tint)
            } else {
                Text("No \(target.liftName) PR yet").font(.caption2).foregroundStyle(.secondary)
            }
        }
        ForEach(line.sets, id: \.self) { set in
            if let reference = set.reference(in: model.book) {
                Text(reference.entry.kg.kgText).font(.headline).foregroundStyle(.tint)
                Text(reference.label).font(.caption2).foregroundStyle(.secondary)
            } else {
                Text(set.missingText).font(.caption2).foregroundStyle(.secondary)
            }
        }
    }
}

struct WatchLiftsView: View {
    @Environment(WatchModel.self) private var model

    var body: some View {
        let recorded = Set(model.book.lifts.map(\.liftID))
        List {
            ForEach(Lift.all.filter { recorded.contains($0.id) }) { row($0) }
            Section("Not recorded yet") { ForEach(Lift.all.filter { !recorded.contains($0.id) }) { row($0) } }
        }
        .navigationTitle("Lifts")
    }

    private func row(_ lift: Lift) -> some View {
        NavigationLink { WatchLiftView(lift: lift) } label: {
            VStack(alignment: .leading) {
                Text(lift.name)
                if let best = model.book.best(lift: lift.id, reps: 1) {
                    Text("1RM \(best.kg.kgText)").font(.footnote).foregroundStyle(.tint)
                }
            }
        }
    }
}

private struct WatchLiftView: View {
    let lift: Lift
    @Environment(WatchModel.self) private var model
    @State private var adding: Int?

    var body: some View {
        List(Lift.trackedReps, id: \.self) { reps in
            let best = model.book.best(lift: lift.id, reps: reps)
            Button { adding = reps } label: {
                HStack {
                    Text("\(reps)RM").foregroundStyle(.secondary)
                    Spacer()
                    VStack(alignment: .trailing) {
                        Text(best?.kg.kgText ?? "Add").font(.headline).foregroundStyle(best == nil ? AnyShapeStyle(.secondary) : AnyShapeStyle(.tint))
                        if let day = best?.day { Text(day.date.formatted(date: .numeric, time: .omitted)).font(.caption2).foregroundStyle(.secondary) }
                    }
                }
            }
        }
        .navigationTitle(lift.name)
        .sheet(item: $adding) { reps in
            WatchAddLift(lift: lift, reps: reps, kg: model.book.workingMax(lift: lift.id, reps: reps).map { Plates.round($0.kg) } ?? 40)
        }
    }
}

extension Int: @retroactive Identifiable { public var id: Int { self } }

private struct WatchAddLift: View {
    let lift: Lift
    let reps: Int
    @State var kg: Double
    @Environment(WatchModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack {
            Text("\(lift.name) \(reps)RM").font(.footnote).foregroundStyle(.secondary)
            Text(kg.kgText)
                .font(.title.bold().monospacedDigit())
                .focusable()
                .digitalCrownRotation($kg, from: 0.5, through: 400, by: 0.5, sensitivity: .medium)
            HStack {
                Button("−2.5") { kg = max(0.5, kg - 2.5) }
                Button("+2.5") { kg = min(400, kg + 2.5) }
            }
            Button("Save for today") {
                model.add(LiftEntry(liftID: lift.id, reps: reps, kg: (kg * 2).rounded() / 2, day: .today))
                dismiss()
            }
            .buttonStyle(.borderedProminent)
        }
    }
}

struct WatchBenchmarksView: View {
    @Environment(WatchModel.self) private var model

    var body: some View {
        let recorded = Set(model.book.benchmarks.map(\.benchmarkID))
        List {
            ForEach(Benchmark.all.filter { recorded.contains($0.id) }) { row($0) }
            Section("Not recorded yet") { ForEach(Benchmark.all.filter { !recorded.contains($0.id) }) { row($0) } }
        }
        .navigationTitle("Benchmarks")
    }

    private func row(_ benchmark: Benchmark) -> some View {
        NavigationLink { WatchBenchmarkView(benchmark: benchmark) } label: {
            VStack(alignment: .leading) {
                Text(benchmark.name)
                if let best = model.book.best(benchmark: benchmark.id) {
                    Text(best.score.formatted).font(.footnote).foregroundStyle(.tint)
                }
            }
        }
    }
}

private struct WatchBenchmarkView: View {
    let benchmark: Benchmark
    @Environment(WatchModel.self) private var model
    @State private var isAdding = false

    var body: some View {
        let best = model.book.best(benchmark: benchmark.id)
        List {
            Button("Add result", systemImage: "plus") { isAdding = true }
            ForEach(model.book.history(benchmark: benchmark.id)) { entry in
                VStack(alignment: .leading) {
                    HStack {
                        Text(entry.score.formatted).font(.headline)
                        if entry.id == best?.id { Image(systemName: "trophy.fill").foregroundStyle(.tint).accessibilityLabel("Personal record") }
                    }
                    Text([entry.day?.date.formatted(date: .numeric, time: .omitted) ?? "No date", entry.note].filter { !$0.isEmpty }.joined(separator: " · "))
                        .font(.caption2).foregroundStyle(.secondary)
                }
            }
            if !benchmark.details.isEmpty { Text(benchmark.details).font(.footnote) }
        }
        .navigationTitle(benchmark.name)
        .sheet(isPresented: $isAdding) { WatchAddBenchmark(benchmark: benchmark, kind: benchmark.kind) }
    }
}

private struct WatchAddBenchmark: View {
    let benchmark: Benchmark
    @State var kind: Score.Kind
    @State private var main = 0
    @State private var extra = 0
    @Environment(WatchModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            HStack {
                switch kind {
                case .time:
                    wheel("Min", $main, 0...120)
                    wheel("Sec", $extra, 0...59)
                case .rounds:
                    wheel("Rounds", $main, 0...100)
                    wheel("Reps", $extra, 0...300)
                case .reps:
                    wheel("Reps", $main, 0...600)
                }
            }
            .frame(height: 100)
            Button("Save for today") {
                let score: Score = switch kind {
                case .time: .time(main * 60 + extra)
                case .rounds: .rounds(main, extra)
                case .reps: .reps(main)
                }
                model.add(BenchmarkEntry(benchmarkID: benchmark.id, score: score, day: .today))
                dismiss()
            }
            .buttonStyle(.borderedProminent)
            .disabled(main + (kind == .reps ? 0 : extra) == 0)
            Picker("Score type", selection: $kind) {
                Text("Time").tag(Score.Kind.time)
                Text("Rounds").tag(Score.Kind.rounds)
                Text("Reps").tag(Score.Kind.reps)
            }
            .pickerStyle(.navigationLink)
        }
        .onChange(of: kind) { main = 0; extra = 0 }
    }

    private func wheel(_ title: String, _ value: Binding<Int>, _ range: ClosedRange<Int>) -> some View {
        VStack(spacing: 2) {
            Text(title).font(.caption2).foregroundStyle(.secondary).accessibilityHidden(true)
            Picker(title, selection: value) { ForEach(range, id: \.self) { Text($0.formatted()) } }
                .pickerStyle(.wheel)
                .labelsHidden()
        }
    }
}
