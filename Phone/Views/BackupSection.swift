import CrossfitterCore
import SwiftUI

struct BackupSection: View {
    @Environment(AppModel.self) private var model
    @State private var isCreating = false
    @State private var isOpening = false
    @State private var document: BackupDocument?
    @State private var error: String?

    var body: some View {
        Section {
            if let name = model.backupName {
                LabeledContent("File", value: name)
                if let saved = model.lastBackup {
                    LabeledContent("Saved", value: saved.formatted(date: .abbreviated, time: .shortened))
                }
                Button("Stop saving to this file", role: .destructive) { model.unlinkBackup() }
            } else {
                Button("Create a file") {
                    do {
                        document = BackupDocument(data: try model.backup.encoded())
                        isCreating = true
                    } catch { self.error = error.localizedDescription }
                }
                .fileExporter(isPresented: $isCreating, document: document, contentType: .json, defaultFilename: "Crossfitter") { result in
                    link(result) { try model.linkBackup(to: $0) }
                }
                Button("Open an existing file") { isOpening = true }
                    .fileImporter(isPresented: $isOpening, allowedContentTypes: [.json]) { result in
                        link(result) { try await model.openBackup($0) }
                    }
            }
            if let problem = error ?? model.backupProblem {
                Label(problem, systemImage: "exclamationmark.triangle").foregroundStyle(.red)
            }
        } header: {
            Text("Storage")
        } footer: {
            Text(model.backupName == nil
                ? "Keep your results in a file in iCloud Drive or another place in Files. The app updates it after every change. Opening an existing file adds its results to this phone."
                : "Updated after every change to your results. Edits made to the file elsewhere are replaced.")
        }
    }

    private func link(_ result: Result<URL, Error>, _ action: @escaping (URL) async throws -> Void) {
        error = nil
        Task {
            do { try await action(result.get()) } catch {
                appLog.error("Linking backup file \(String(describing: result), privacy: .public) failed: \(error, privacy: .public)")
                self.error = error is DecodingError ? "This is not a Crossfitter file." : error.localizedDescription
            }
        }
    }
}
