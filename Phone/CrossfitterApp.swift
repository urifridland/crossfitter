import BackgroundTasks
import SwiftUI
import UserNotifications

@main
struct CrossfitterApp: App {
    static let refreshTask = "com.urifridland.crossfitter.refresh"

    @UIApplicationDelegateAdaptor private var delegate: AppDelegate
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(AppModel.shared)
                .tint(.orange)
        }
        .onChange(of: phase) { _, phase in
            switch phase {
            case .active:
                AppModel.shared.writeBackup()
                Task { await AppModel.shared.refreshIfStale() }
            case .background: scheduleRefresh()
            default: break
            }
        }
        .backgroundTask(.appRefresh(Self.refreshTask)) {
            await scheduleRefresh()
            await AppModel.shared.refreshWorkouts()
        }
    }

    private func scheduleRefresh() {
        guard AppModel.shared.isSignedIn else { return }
        let request = BGAppRefreshTaskRequest(identifier: Self.refreshTask)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 2 * 3600)
        do {
            try BGTaskScheduler.shared.submit(request)
        } catch {
            appLog.error("Could not schedule background refresh \(Self.refreshTask, privacy: .public): \(error, privacy: .public)")
        }
    }
}

/// Launch-time wiring that must exist even when iOS starts the app in the background for the watch.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        WatchLink.shared.activate()
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let id = response.notification.request.identifier
        await MainActor.run { AppModel.shared.openPrompt(id: id) }
    }
}
