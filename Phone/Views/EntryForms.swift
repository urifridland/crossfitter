import CrossfitterCore
import SwiftUI

struct LiftForm: View {
    @State var entry: LiftEntry
    let isNew: Bool
    @State private var weight = ""
    @FocusState private var weightFocused: Bool
    @Environment(AppModel.self) private var model

    private var kg: Double? {
        Double(weight.replacingOccurrences(of: ",", with: ".")).flatMap { $0 > 0 && $0 < 1000 ? $0 : nil }
    }

    var body: some View {
        FormSheet(title: Lift.find(entry.liftID)?.name ?? "Lift", isNew: isNew, canSave: kg != nil) {
            entry.kg = kg!
            model.save(entry)
        } delete: {
            model.delete(entry: entry.id)
        } content: {
            Section {
                Picker("Rep max", selection: $entry.reps) {
                    ForEach(Lift.trackedReps, id: \.self) { Text("\($0)RM").tag($0) }
                }
                .pickerStyle(.segmented)
                LabeledContent("Weight (kg)") {
                    TextField("0", text: $weight).keyboardType(.decimalPad).multilineTextAlignment(.trailing).focused($weightFocused)
                }
                if let best = model.book.best(lift: entry.liftID, reps: entry.reps), best.id != entry.id {
                    LabeledContent("Current \(entry.reps)RM", value: best.kg.kgText)
                }
            }
            DayAndNote(day: $entry.day, note: $entry.note)
        }
        .onAppear {
            if entry.kg > 0 { weight = entry.kg.formatted(.number.precision(.fractionLength(0...2)).grouping(.never)) }
            weightFocused = isNew
        }
    }
}

struct BenchmarkForm: View {
    @State var entry: BenchmarkEntry
    let isNew: Bool
    @State private var main = ""
    @State private var extra = ""
    @Environment(AppModel.self) private var model

    private var score: Score? {
        guard let first = Int(main), first >= 0 else { return nil }
        let second = extra.isEmpty ? 0 : Int(extra)
        guard let second, second >= 0 else { return nil }
        switch entry.score.kind {
        case .time: return second < 60 && first * 60 + second > 0 ? .time(first * 60 + second) : nil
        case .rounds: return first + second > 0 ? .rounds(first, second) : nil
        case .reps: return first > 0 ? .reps(first) : nil
        }
    }

    var body: some View {
        FormSheet(title: Benchmark.find(entry.benchmarkID)?.name ?? "Benchmark", isNew: isNew, canSave: score != nil) {
            entry.score = score!
            model.save(entry)
        } delete: {
            model.delete(entry: entry.id)
        } content: {
            Section {
                Picker("Score", selection: $entry.score.kind) {
                    Text("Time").tag(Score.Kind.time)
                    Text("Rounds").tag(Score.Kind.rounds)
                    Text("Reps").tag(Score.Kind.reps)
                }
                .pickerStyle(.segmented)
                switch entry.score.kind {
                case .time:
                    number("Minutes", $main)
                    number("Seconds", $extra)
                case .rounds:
                    number("Full rounds", $main)
                    number("Extra reps", $extra)
                case .reps:
                    number("Reps", $main)
                }
            }
            DayAndNote(day: $entry.day, note: $entry.note)
        }
        .onAppear {
            guard !isNew else { return }
            let score = entry.score
            main = String(score.kind == .time ? score.value / 60 : score.value)
            extra = String(score.kind == .time ? score.value % 60 : score.extraReps)
        }
    }

    private func number(_ title: String, _ text: Binding<String>) -> some View {
        LabeledContent(title) { TextField("0", text: text).keyboardType(.numberPad).multilineTextAlignment(.trailing) }
    }
}

private struct DayAndNote: View {
    @Binding var day: Day?
    @Binding var note: String

    var body: some View {
        Section {
            Toggle("Date known", isOn: Binding { day != nil } set: { day = $0 ? .today : nil })
            if let current = day {
                DatePicker("Date", selection: Binding { current.date } set: { day = Day($0) }, in: ...Date.now.addingTimeInterval(86400), displayedComponents: .date)
            }
            TextField("Notes, e.g. RX or load", text: $note, axis: .vertical)
        }
    }
}

private struct FormSheet<Content: View>: View {
    let title: String
    let isNew: Bool
    let canSave: Bool
    let save: () -> Void
    let delete: () -> Void
    @ViewBuilder let content: Content
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                content
                if !isNew {
                    Button("Delete result", role: .destructive) { delete(); dismiss() }
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button("Save") { save(); dismiss() }.disabled(!canSave) }
            }
        }
    }
}
