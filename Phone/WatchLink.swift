import CrossfitterCore
import Foundation
import WatchConnectivity

final class WatchLink: NSObject, WCSessionDelegate {
    static let shared = WatchLink()

    func activate() {
        guard WCSession.isSupported() else { return }
        WCSession.default.delegate = self
        WCSession.default.activate()
    }

    func send(_ snapshot: WatchSnapshot) {
        guard WCSession.isSupported() else { return }
        let session = WCSession.default
        guard session.activationState == .activated, session.isPaired, session.isWatchAppInstalled else { return }
        do {
            let data = try snapshot.encoded()
            try session.updateApplicationContext(["snapshot": data])
            appLog.info("Sent watch snapshot: \(data.count) bytes, \(snapshot.book.lifts.count) lifts, \(snapshot.book.benchmarks.count) benchmark results, \(snapshot.workouts.count) workout days")
        } catch {
            appLog.error("Sending watch snapshot with \(snapshot.book.lifts.count) lifts failed: \(error, privacy: .public)")
        }
    }

    private func sendCurrent() {
        Task { @MainActor in self.send(AppModel.shared.watchSnapshot) }
    }

    func session(_ session: WCSession, activationDidCompleteWith state: WCSessionActivationState, error: Error?) {
        appLog.info("Watch session activation state=\(state.rawValue) paired=\(session.isPaired) installed=\(session.isWatchAppInstalled) error=\(String(describing: error), privacy: .public)")
        sendCurrent()
    }

    func sessionWatchStateDidChange(_ session: WCSession) { sendCurrent() }
    func sessionDidBecomeInactive(_ session: WCSession) {}
    func sessionDidDeactivate(_ session: WCSession) { session.activate() }

    func session(_ session: WCSession, didReceiveUserInfo info: [String: Any]) {
        do {
            let lift = try (info["lift"] as? Data).map { try JSONDecoder().decode(LiftEntry.self, from: $0) }
            let benchmark = try (info["benchmark"] as? Data).map { try JSONDecoder().decode(BenchmarkEntry.self, from: $0) }
            Task { @MainActor in AppModel.shared.receiveFromWatch(lift: lift, benchmark: benchmark) }
        } catch {
            appLog.error("Could not decode a watch entry with keys \(info.keys.sorted(), privacy: .public): \(error, privacy: .public)")
        }
    }
}
