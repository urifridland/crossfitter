import CrossfitterCore
import SwiftUI

struct SettingsView: View {
    @Environment(AppModel.self) private var model
    @State private var showsSignIn = false
    @State private var showsExperience = false

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            Form {
                Section {
                    Button { showsExperience = true } label: {
                        LabeledContent("Started CrossFit", value: model.crossfitStart.map { dateText($0) } ?? "Not set")
                    }
                    .foregroundStyle(Color.primary)
                } footer: {
                    Text("Highlights your group in each workout.")
                }
                Section("Records") {
                    NavigationLink("Import from a note") { ImportView() }
                    LabeledContent("Lift results", value: model.book.lifts.count.formatted())
                    LabeledContent("Benchmark results", value: model.book.benchmarks.count.formatted())
                }
                BackupSection()
                Section {
                    if model.isSignedIn {
                        if let last = model.lastRefresh {
                            LabeledContent("Updated", value: last.formatted(date: .abbreviated, time: .shortened))
                        }
                        Button("Sign out", role: .destructive) { model.signOut() }
                    } else {
                        Button("Sign in") { showsSignIn = true }
                    }
                } header: {
                    Text("Arbox")
                } footer: {
                    Text("Uses the same private service as the Arbox app, so it may stop working if Arbox changes it.")
                }
                if !model.trackNames.isEmpty {
                    Section {
                        ForEach(model.trackNames, id: \.self) { name in
                            Toggle(name, isOn: Binding { model.isTrackVisible(name) } set: { model.setTrack(name, visible: $0) })
                        }
                    } header: {
                        Text("Class types")
                    } footer: {
                        Text("Hidden types are left out of your workouts, your watch and your reminders.")
                    }
                }
                Section {
                    DatePicker("Remind me at", selection: $model.reminderTime, displayedComponents: .hourAndMinute)
                } header: {
                    Text("Test day reminders")
                } footer: {
                    Text("Sent when you're signed up for a class in Arbox, the workout tests a rep max or a benchmark, and you haven't logged it. If your class ends later than this time, the reminder comes 15 minutes after it.")
                }
            }
            .navigationTitle("Settings")
            .sheet(isPresented: $showsSignIn) { SignInView() }
            .sheet(isPresented: $showsExperience) { ExperienceView() }
        }
    }
}

struct SignInView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var email = ""
    @State private var password = ""
    @State private var error: String?
    @State private var isWorking = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Email", text: $email).textContentType(.username).keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never).autocorrectionDisabled()
                    SecureField("Password", text: $password).textContentType(.password)
                } footer: {
                    Text("Sent only to Arbox. Your password is not stored on this phone.")
                }
                if let error { Text(error).foregroundStyle(.red) }
            }
            .navigationTitle("Arbox")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    if isWorking { ProgressView() } else {
                        Button("Sign in", action: signIn).disabled(email.isEmpty || password.isEmpty)
                    }
                }
            }
        }
    }

    private func signIn() {
        isWorking = true
        error = nil
        Task {
            defer { isWorking = false }
            do {
                try await model.signIn(email: email.trimmingCharacters(in: .whitespaces), password: password)
                dismiss()
            } catch {
                self.error = error.localizedDescription
            }
        }
    }
}

struct ImportView: View {
    @Environment(AppModel.self) private var model
    @State private var text = ""
    @State private var addedCount: Int?

    var body: some View {
        let result = NoteImporter.parse(text)
        let found = result.book.lifts.count + result.book.benchmarks.count
        Form {
            Section {
                TextEditor(text: $text).frame(height: 180).font(.footnote.monospaced()).autocorrectionDisabled()
                PasteButton(payloadType: String.self) { strings in
                    Task { @MainActor in text = strings.joined(separator: "\n") }
                }
            } footer: {
                Text("Paste your whole PR note. Results you already have are not added twice.")
            }
            if let addedCount {
                Label("Added \(addedCount) results", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
            } else if found > 0 {
                Section {
                    LabeledContent("Lift results", value: result.book.lifts.count.formatted())
                    LabeledContent("Benchmark results", value: result.book.benchmarks.count.formatted())
                    Button("Import \(found) results") { addedCount = model.importBook(result.book) }.bold()
                }
            }
            if !result.skipped.isEmpty {
                Section("Skipped lines") {
                    ForEach(result.skipped, id: \.self) { skipped in
                        VStack(alignment: .leading) {
                            Text(skipped.line).font(.subheadline)
                            Text(skipped.reason).font(.caption).foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
        .onChange(of: text) { addedCount = nil }
        .navigationTitle("Import")
        .navigationBarTitleDisplayMode(.inline)
    }
}
