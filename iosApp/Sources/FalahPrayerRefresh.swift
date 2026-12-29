import BackgroundTasks
import UIKit

@MainActor
final class FalahAppDelegate: NSObject, UIApplicationDelegate {
    private static let prayerRefreshID = "com.alfalah.ios.prayer-refresh"

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Self.prayerRefreshID, using: .main) { task in
            let work = Task { @MainActor in
                let success = await FalahModel.shared.refreshPrayerNotificationsInBackground()
                task.setTaskCompleted(success: success && !Task.isCancelled)
            }
            task.expirationHandler = { work.cancel() }
        }
        return true
    }

    static func requestPrayerRefresh() {
        let request = BGAppRefreshTaskRequest(identifier: prayerRefreshID)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 24 * 60 * 60)
        // Background refresh can be disabled. The app still refreshes when opened.
        try? BGTaskScheduler.shared.submit(request)
    }

    static func cancelPrayerRefresh() {
        BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: prayerRefreshID)
    }
}
