import BackgroundTasks
import Shared
import SwiftUI
import UserNotifications

/// Where a tapped reminder or the share extension asked to go, picked up by the tab shell
/// (`MainView`) once it's showing. The iOS side of Android's `opensimmer://reminder/…` links and
/// `ExternalNavRequests`.
enum NotificationRoute: Equatable {
    case mealPlan(day: Int, openCart: Bool)
    case recipe(String)
    case sharedImport(SharedImportRoute)
}

@MainActor
@Observable
final class NotificationRoutes {
    static let shared = NotificationRoutes()
    var pending: NotificationRoute?

    /// Takes what the share extension left when it opened the app.
    func takeShareRequest() {
        guard let request = ShareOpenRequests.shared.take() else { return }
        pending = switch request.destination {
        case .NewImport: .sharedImport(.link(request.value))
        case .Recipe: .sharedImport(.recipe(request.value))
        case .Import: .sharedImport(.job(request.value))
        }
    }
}

/// Starts the background services, routes notification taps and runs the background tasks for
/// reminders and offline recipes. The counterpart of Android's `OpenSimmer` application and `ReminderReceiver`.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    private typealias Names = IosReminderNotifications

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        let center = UNUserNotificationCenter.current()
        // Set before launch finishes, so a tap that launched the app still arrives.
        center.delegate = self
        center.setNotificationCategories(Self.categories)
        // On the main queue: the handlers are main-actor code (they only start a Task), and Swift 6
        // stops the app if main-actor code runs on the background queue `nil` would pick.
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Names.shared.REFRESH_TASK, using: .main) { task in
            guard let task = task as? BGAppRefreshTask else { return }
            Self.handleRefresh(task)
        }
        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: IosBackgroundServices.shared.offlineSyncTask, using: .main
        ) { task in
            guard let task = task as? BGProcessingTask else { return }
            Self.handleOfflineSync(task)
        }
        IosBackgroundServices.shared.start()
        return true
    }

    // The completion-handler forms, not the async ones: UIKit asserts its handler runs on the main
    // thread, and an async delegate method hands it back from a background thread, which crashed
    // the app on every tap.

    /// Reminders show as banners in the foreground too. Cook timers stay quiet there: cook mode
    /// already buzzes and shows the finish.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        let reminder = Names.shared.isReminder(identifier: notification.request.identifier)
        completionHandler(reminder ? [.banner, .list, .sound] : [])
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let route = Self.route(for: response)
        // UIKit's handler isn't marked Sendable but may be called from any thread; it's called
        // once, on the main queue, which is what UIKit asks for.
        nonisolated(unsafe) let completionHandler = completionHandler
        DispatchQueue.main.async {
            if let route { NotificationRoutes.shared.pending = route }
            completionHandler()
        }
    }

    /// Where a tap on a reminder, or on one of its buttons, goes; nil for other notifications.
    private nonisolated static func route(for response: UNNotificationResponse) -> NotificationRoute? {
        let request = response.notification.request
        guard Names.shared.isReminder(identifier: request.identifier) else { return nil }
        let info = request.content.userInfo
        let day = (info[Names.shared.KEY_DATE] as? String).flatMap(PlanDay.epochDay(iso:))
        let recipeId = info[Names.shared.KEY_RECIPE] as? String
        return switch response.actionIdentifier {
        case Names.shared.ACTION_VIEW_RECIPE: recipeId.map { .recipe($0) }
        case Names.shared.ACTION_ADD_TO_LIST: day.map { .mealPlan(day: $0, openCart: true) }
        default: day.map { .mealPlan(day: $0, openCart: false) }
        }
    }

    /// The buttons under a reminder, one category for each combination a reminder can offer.
    private static var categories: Set<UNNotificationCategory> {
        let viewRecipe = UNNotificationAction(
            identifier: Names.shared.ACTION_VIEW_RECIPE,
            title: String(localized: "View recipe"),
            options: [.foreground]
        )
        let addToList = UNNotificationAction(
            identifier: Names.shared.ACTION_ADD_TO_LIST,
            title: String(localized: "Add to list"),
            options: [.foreground]
        )
        func category(_ id: String, _ actions: [UNNotificationAction]) -> UNNotificationCategory {
            UNNotificationCategory(identifier: id, actions: actions, intentIdentifiers: [])
        }
        return [
            category(Names.shared.CATEGORY_PLAIN, []),
            category(Names.shared.CATEGORY_RECIPE, [viewRecipe]),
            category(Names.shared.CATEGORY_LIST, [addToList]),
            category(Names.shared.CATEGORY_RECIPE_LIST, [viewRecipe, addToList]),
        ]
    }

    /// The daily offline recipes sync; it asks for the next one itself.
    private static func handleOfflineSync(_ task: BGProcessingTask) {
        let work = Task {
            let synced = (try? await IosBackgroundServices.shared.syncOfflineRecipes()) ?? false
            task.setTaskCompleted(success: synced)
        }
        // Sendable, so not main-actor: the system may call it from any queue.
        task.expirationHandler = { @Sendable in work.cancel() }
    }

    /// Fetches the coming days of the plan and words the reminders again, which also asks for the
    /// next refresh while any reminder is on.
    private static func handleRefresh(_ task: BGAppRefreshTask) {
        let work = Task {
            let fetched = (try? await IosBackgroundServices.shared.refreshForReminders()) ?? false
            task.setTaskCompleted(success: fetched)
        }
        // Sendable, so not main-actor: the system may call it from any queue.
        task.expirationHandler = { @Sendable in work.cancel() }
    }
}
