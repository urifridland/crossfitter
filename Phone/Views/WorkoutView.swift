import CrossfitterCore
import SwiftUI

struct WorkoutView: View {
    @Environment(AppModel.self) private var model
    @State private var day = Day.today
    @State private var showsSignIn = false
    @State private var showsExperience = false

    var body: some View {
        NavigationStack {
            List {
                if !model.duePrompts.isEmpty {
                    Section("Log your result") {
                        ForEach(model.duePrompts) { prompt in
                            Button { model.form = EntryForm(prompt: prompt) } label: {
                                HStack {
                                    VStack(alignment: .leading) {
                                        Text(prompt.title).font(.headline).foregroundStyle(Color.primary)
                                        Text(prompt.day.relativeName).font(.subheadline).foregroundStyle(Color.secondary)
                                    }
                                    Spacer()
                                    Image(systemName: "square.and.pencil")
                                }
                            }
                            .swipeActions {
                                Button("Skip") { model.dismiss(prompt) }.tint(.gray)
                            }
                        }
                    }
                }
                if let error = model.refreshError {
                    Label(error, systemImage: "exclamationmark.triangle").foregroundStyle(.red)
                }
                if !model.isSignedIn {
                    Section {
                        Button("Sign in to Arbox") { showsSignIn = true }
                    } footer: {
                        Text("See your gym's workouts with every percentage turned into kilos from your PRs.")
                    }
                }
                ForEach(model.bookings(on: day), id: \.self) { booking in
                    Label("Signed up: \(booking.name), \(booking.timeText)", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
                }
                let tracks = model.tracks(on: day)
                let parts = tracks.map { WorkoutPart.parts(of: $0, start: model.crossfitStart, on: day) }
                if model.crossfitStart == nil && !tracks.isEmpty {
                    Button("Set when you started CrossFit to see your group", systemImage: "person.fill.checkmark") { showsExperience = true }
                }
                ForEach(Array(zip(tracks, parts)), id: \.0) { track, parts in
                    ForEach(parts) { part in
                        PartSection(part: part, category: tracks.count > 1 && part == parts.first ? track.category : nil, book: model.book)
                    }
                }
                if model.isSignedIn && tracks.isEmpty && model.refreshError == nil {
                    ContentUnavailableView(
                        model.isRefreshing ? "Loading workouts" : "No workout posted",
                        systemImage: "calendar",
                        description: Text(model.isRefreshing ? "" : day < .today ? "Nothing was posted for this day." : "Coaches usually post a few days ahead. Pull down to check again."))
                        .listRowBackground(Color.clear)
                }
            }
            // Without a new identity, rows keep the previous day's height and cut off longer text.
            .id(day)
            .navigationTitle(day.relativeName)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    DatePicker("Day", selection: Binding { day.date } set: { day = Day($0) },
                               in: Day.today.adding(days: -AppModel.historyDays).date...Day.today.adding(days: 6).date, displayedComponents: .date)
                        .labelsHidden()
                    Button("Previous day", systemImage: "chevron.left") { day = day.adding(days: -1) }
                        .disabled(day <= Day.today.adding(days: -AppModel.historyDays))
                    Button("Next day", systemImage: "chevron.right") { day = day.adding(days: 1) }
                        .disabled(day >= Day.today.adding(days: 6))
                }
            }
            .refreshable { await model.refreshWorkouts() }
            .sheet(isPresented: $showsSignIn) { SignInView() }
            .sheet(isPresented: $showsExperience) { ExperienceView() }
        }
    }
}

private struct PartSection: View {
    let part: WorkoutPart
    let category: String?
    let book: RecordBook

    var body: some View {
        Section {
            VStack(alignment: .leading, spacing: 8) {
                if let headline = part.headline { LineView(line: headline, book: book, font: .headline) }
                ForEach(part.lines) { LineView(line: $0, book: book) }
                if !part.notes.isEmpty {
                    Divider()
                    Text("Notes").font(.caption.bold()).foregroundStyle(.secondary)
                    ForEach(part.notes) { LineView(line: $0, book: book, font: .footnote) }
                }
            }
            .textSelection(.enabled)
            .padding(.leading, 8)
            .overlay(alignment: .leading) { Capsule().fill(part.kind.color).frame(width: 4).padding(.leading, -6) }
        } header: {
            HStack {
                Label(part.title, systemImage: part.kind.symbol).font(.headline).foregroundStyle(part.kind.color)
                Spacer()
                if let category { Text(category) }
            }
            .textCase(nil)
        }
    }
}

private struct LineView: View {
    let line: WorkoutLine
    let book: RecordBook
    var font = Font.body

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(line.text)
                .font(font)
                .fontWeight(line.group == .mine ? .semibold : nil)
                .foregroundStyle(line.group == .other ? .secondary : .primary)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, minHeight: line.isBlank ? 6 : nil, maxHeight: line.isBlank ? 6 : nil, alignment: .leading)
            ForEach(line.targets, id: \.self) { TargetView(target: $0, book: book) }
            ForEach(line.sets, id: \.self) { SetView(target: $0, book: book) }
        }
        .padding(line.group == .mine ? 10 : 0)
        .background(line.group == .mine ? AnyShapeStyle(.tint.opacity(0.15)) : AnyShapeStyle(.clear), in: .rect(cornerRadius: 10))
        .accessibilityHint(line.group == .mine ? "Your group" : "")
    }
}

private struct SetView: View {
    let target: SetTarget
    let book: RecordBook

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let reference = target.reference(in: book) {
                Text(reference.entry.kg.kgText).font(.title3.bold()).foregroundStyle(.tint)
                Text((reference.missing.map { "No \($0) yet. " } ?? "") + "Your \(reference.label)"
                    + (reference.entry.day.map { ", \(dateText($0))" } ?? ""))
                    .font(.caption).foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            } else {
                Text(target.missingText).font(.caption).foregroundStyle(.secondary)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

private extension WorkoutPart.Kind {
    var color: Color {
        switch self {
        case .strength: .blue
        case .skill: .purple
        case .metcon: .red
        case .warmup: .yellow
        case .accessory: .teal
        case .cooldown: .green
        case .other: .gray
        }
    }

    var symbol: String {
        switch self {
        case .strength: "dumbbell.fill"
        case .skill: "figure.gymnastics"
        case .metcon: "flame.fill"
        case .warmup: "figure.walk"
        case .accessory: "figure.strengthtraining.functional"
        case .cooldown: "figure.cooldown"
        case .other: "list.bullet"
        }
    }
}

private struct TargetView: View {
    let target: LoadTarget
    let book: RecordBook

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let load = target.loadText(with: book) {
                Text(load).font(.title3.bold()).foregroundStyle(.tint)
            }
            Text(target.basisText(with: book)).font(.caption).foregroundStyle(.secondary)
        }
        .padding(.leading, 12)
        .overlay(alignment: .leading) { Capsule().fill(.tint).frame(width: 3) }
        .accessibilityElement(children: .combine)
    }
}
