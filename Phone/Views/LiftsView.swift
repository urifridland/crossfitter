import Charts
import CrossfitterCore
import SwiftUI

struct LiftsView: View {
    @Environment(AppModel.self) private var model
    @State private var search = ""

    var body: some View {
        let lifts = Lift.all.filter { search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) }
        let recordedIDs = Set(model.book.lifts.map(\.liftID))
        let recorded = lifts.filter { recordedIDs.contains($0.id) }
        let others = lifts.filter { !recordedIDs.contains($0.id) }
        NavigationStack {
            List {
                ForEach(recorded) { lift in
                    NavigationLink(value: lift.id) { LiftRow(lift: lift, book: model.book) }
                }
                if !others.isEmpty {
                    Section("Not recorded yet") {
                        ForEach(others) { lift in NavigationLink(lift.name, value: lift.id) }
                    }
                }
            }
            .navigationTitle("Lifts")
            .searchable(text: $search)
            .navigationDestination(for: String.self) { LiftDetail(lift: Lift.find($0)!) }
        }
    }
}

private struct LiftRow: View {
    let lift: Lift
    let book: RecordBook

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(lift.name).font(.headline)
            HStack {
                ForEach(Lift.trackedReps, id: \.self) { reps in
                    let best = book.best(lift: lift.id, reps: reps)
                    VStack(spacing: 2) {
                        Text("\(reps)RM").font(.caption2).foregroundStyle(.secondary)
                        Text(best.map { $0.kg.formatted(.number.precision(.fractionLength(0...2))) } ?? "–")
                            .font(.subheadline.monospacedDigit().weight(best == nil ? .regular : .semibold))
                            .foregroundStyle(best == nil ? .tertiary : .primary)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                }
            }
        }
        .padding(.vertical, 2)
    }
}

struct LiftDetail: View {
    let lift: Lift
    @Environment(AppModel.self) private var model
    @State private var reps = 1

    var body: some View {
        let history = model.book.history(lift: lift.id, reps: reps)
        let best = model.book.best(lift: lift.id, reps: reps)
        List {
            Section {
                Picker("Rep max", selection: $reps) {
                    ForEach(Lift.trackedReps, id: \.self) { Text("\($0)RM").tag($0) }
                }
                .pickerStyle(.segmented)
                if let best {
                    LabeledContent("Best") { Text(best.kg.kgText).font(.title2.bold()).foregroundStyle(.tint) }
                }
                let points = history.compactMap { entry in entry.day.map { ProgressPoint(id: entry.id, date: $0.date, value: entry.kg) } }
                if points.count > 1 {
                    ProgressChart(points: points) { $0.kgText }
                }
            }
            Section("History") {
                if history.isEmpty { Text("No \(reps)RM recorded").foregroundStyle(.secondary) }
                ForEach(history) { entry in
                    HistoryRow(title: entry.kg.kgText, day: entry.day, note: entry.note, isBest: entry.id == best?.id) {
                        model.form = .lift(entry, isNew: false)
                    }
                }
                .onDelete { offsets in offsets.map { history[$0].id }.forEach(model.delete) }
            }
        }
        .navigationTitle(lift.name)
        .toolbar {
            Button("Add result", systemImage: "plus") {
                model.form = .lift(LiftEntry(liftID: lift.id, reps: reps, kg: 0, day: .today), isNew: true)
            }
        }
        .onAppear {
            if history.isEmpty, let first = Lift.trackedReps.first(where: { model.book.best(lift: lift.id, reps: $0) != nil }) { reps = first }
        }
    }
}

struct ProgressPoint: Identifiable {
    let id: UUID
    let date: Date
    let value: Double
}

struct ProgressChart: View {
    let points: [ProgressPoint]
    let label: (Double) -> String

    var body: some View {
        Chart(points) { point in
            LineMark(x: .value("Date", point.date), y: .value("Result", point.value))
            PointMark(x: .value("Date", point.date), y: .value("Result", point.value))
        }
        .chartYScale(domain: .automatic(includesZero: false))
        .chartXAxis {
            AxisMarks(values: .automatic(desiredCount: 4)) { _ in
                AxisGridLine()
                AxisValueLabel(format: .dateTime.month(.abbreviated).year(.twoDigits))
            }
        }
        .chartYAxis {
            AxisMarks { value in
                AxisGridLine()
                AxisValueLabel { if let number = value.as(Double.self) { Text(label(number)) } }
            }
        }
        .frame(height: 200)
        .padding(.vertical, 8)
    }
}

struct HistoryRow: View {
    let title: String
    let day: Day?
    let note: String
    let isBest: Bool
    let edit: () -> Void

    var body: some View {
        Button(action: edit) {
            VStack(alignment: .leading, spacing: 2) {
                HStack {
                    Text(title).font(.headline.monospacedDigit()).foregroundStyle(Color.primary)
                    if isBest { Image(systemName: "trophy.fill").font(.caption).foregroundStyle(.tint).accessibilityLabel("Personal record") }
                    Spacer()
                    Text(dateText(day)).font(.subheadline).foregroundStyle(Color.secondary)
                }
                if !note.isEmpty { Text(note).font(.subheadline).foregroundStyle(Color.secondary) }
            }
        }
    }
}
