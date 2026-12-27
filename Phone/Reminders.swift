import CrossfitterCore
import Foundation
import UserNotifications

@MainActor
enum Reminders {
    private static var current: Task<Void, Never>?

    static func requestPermission() async {
        do {
            let granted = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
            appLog.info("Notification permission granted=\(granted)")
        } catch {
            appLog.error("Requesting notification permission failed: \(error, privacy: .public)")
        }
    }

    /// Replaces all scheduled reminders with one per unlogged test, on its day.
    static func schedule(_ prompts: [TestPrompt], minutesAfterMidnight: (Day) -> Int) {
        let timed = prompts.map { ($0, minutesAfterMidnight($0.day)) }
        current?.cancel()
        current = Task {
            let center = UNUserNotificationCenter.current()
            center.removeAllPendingNotificationRequests()
            for (prompt, minutes) in timed {
                if Task.isCancelled { return }
                let time = DateComponents(year: prompt.day.year, month: prompt.day.month, day: prompt.day.day, hour: minutes / 60, minute: minutes % 60)
                guard let date = Calendar(identifier: .gregorian).date(from: time), date > Date() else { continue }
                let content = UNMutableNotificationContent()
                content.title = "Log your \(prompt.title)"
                content.body = "Today's workout was a test. How did it go?"
                content.sound = .default
                let trigger = UNCalendarNotificationTrigger(dateMatching: time, repeats: false)
                do {
                    try await center.add(UNNotificationRequest(identifier: prompt.id, content: content, trigger: trigger))
                } catch {
                    appLog.error("Scheduling reminder \(prompt.id, privacy: .public) for \(date, privacy: .public) failed: \(error, privacy: .public)")
                }
            }
        }
    }
}
