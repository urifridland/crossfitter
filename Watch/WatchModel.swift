import CrossfitterCore
import Foundation
import Observation
import OSLog
import WatchConnectivity

private let log = Logger(subsystem: "com.urifridland.crossfitter.watchkitapp", category: "sync")

/// Shows the phone's last snapshot plus whatever was logged here and has not reached the phone yet.
@MainActor @Observable
final class WatchModel {
    static let shared = WatchModel()

    private struct Saved: Codable {
        var snapshot = WatchSnapshot()
        var pending = RecordBook()
    }

    private var saved = Saved()
    private let file = URL.applicationSupportDirectory.appending(path: "watch.json")
    private let link = PhoneLink()

    private init() {
        if FileManager.default.fileExists(atPath: file.path) {
            do {
                saved = try JSONDecoder().decode(Saved.self, from: Data(contentsOf: file))
            } catch {
                log.error("Could not read \(self.file.path, privacy: .public), waiting for a new phone snapshot: \(error, privacy: .public)")
            }
        }
        link.activate()
    }

    var book: RecordBook {
        RecordBook(lifts: saved.snapshot.book.lifts + saved.pending.lifts, benchmarks: saved.snapshot.book.benchmarks + saved.pending.benchmarks)
    }

    func tracks(on day: Day) -> [WorkoutTrack] { saved.snapshot.workouts.first { $0.day == day }?.tracks ?? [] }

    var crossfitStart: Day? { saved.snapshot.crossfitStart }

    func add(_ entry: LiftEntry) {
        saved.pending.lifts.append(entry)
        persist()
        link.send(entry, key: "lift", id: entry.id)
    }

    func add(_ entry: BenchmarkEntry) {
        saved.pending.benchmarks.append(entry)
        persist()
        link.send(entry, key: "benchmark", id: entry.id)
    }

    fileprivate func receive(_ snapshot: WatchSnapshot) {
        let received = Set(snapshot.receivedIDs)
        saved.snapshot = snapshot
        saved.pending.lifts.removeAll { received.contains($0.id) }
        saved.pending.benchmarks.removeAll { received.contains($0.id) }
        log.info("Received snapshot: \(snapshot.book.lifts.count) lifts, \(snapshot.book.benchmarks.count) benchmark results, still pending \(self.saved.pending.lifts.count + self.saved.pending.benchmarks.count)")
        persist()
    }

    private func persist() {
        do {
            try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
            try JSONEncoder().encode(saved).write(to: file, options: .atomic)
        } catch {
            log.fault("Could not save \(self.saved.pending.lifts.count) pending lifts and \(self.saved.pending.benchmarks.count) pending benchmark results to \(self.file.path, privacy: .public): \(error, privacy: .public)")
        }
    }
}

private final class PhoneLink: NSObject, WCSessionDelegate {
    func activate() {
        WCSession.default.delegate = self
        WCSession.default.activate()
    }

    /// Queued by the system and delivered later when the phone is out of reach.
    func send(_ entry: some Encodable, key: String, id: UUID) {
        do {
            WCSession.default.transferUserInfo([key: try JSONEncoder().encode(entry)])
            log.info("Queued \(key, privacy: .public) \(id, privacy: .public) for the phone, activation=\(WCSession.default.activationState.rawValue)")
        } catch {
            log.error("Encoding \(key, privacy: .public) \(id, privacy: .public) for the phone failed: \(error, privacy: .public)")
        }
    }

    private func apply(_ context: [String: Any]) {
        guard let data = context["snapshot"] as? Data else { return }
        do {
            let snapshot = try WatchSnapshot(encoded: data)
            Task { @MainActor in WatchModel.shared.receive(snapshot) }
        } catch {
            log.error("Could not decode a \(data.count) byte phone snapshot: \(error, privacy: .public)")
        }
    }

    func session(_ session: WCSession, activationDidCompleteWith state: WCSessionActivationState, error: Error?) {
        log.info("Phone session activation state=\(state.rawValue) error=\(String(describing: error), privacy: .public)")
        apply(session.receivedApplicationContext)
    }

    func session(_ session: WCSession, didReceiveApplicationContext context: [String: Any]) { apply(context) }
}
