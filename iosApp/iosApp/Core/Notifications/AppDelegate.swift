import BackgroundTasks
import Shared
import SwiftUI
import UserNotifications

/// Where a tapped reminder asked to go, picked up by the tab shell (`MainView`) once it's showing.
/// The iOS side of the `simmerly://reminder/…` links Android's notifications open.
enum NotificationRoute: Equatable {
    case mealPlan(day: Int, openCart: Bool)
    case recipe(String)
}

@MainActor
@Observable
final class NotificationRoutes {
    static let shared = NotificationRoutes()
    var pending: NotificationRoute?
}

/// Starts the background services, routes notification taps and runs the reminders' background
/// refresh. The counterpart of Android's `Simmerly` application and `ReminderReceiver`.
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
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Names.shared.REFRESH_TASK, using: nil) { task in
            guard let task = task as? BGAppRefreshTask else { return }
            Self.handleRefresh(task)
        }
        IosBackgroundServices.shared.start()
        return true
    }

    /// Reminders show as banners in the foreground too. Cook timers stay quiet there: cook mode
    /// already buzzes and shows the finish.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        Names.shared.isReminder(identifier: notification.request.identifier) ? [.banner, .list, .sound] : []
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let request = response.notification.request
        guard Names.shared.isReminder(identifier: request.identifier) else { return }
        let info = request.content.userInfo
        let day = (info[Names.shared.KEY_DATE] as? String).flatMap(PlanDay.epochDay(iso:))
        let recipeId = info[Names.shared.KEY_RECIPE] as? String
        let route: NotificationRoute? = switch response.actionIdentifier {
        case Names.shared.ACTION_VIEW_RECIPE: recipeId.map { .recipe($0) }
        case Names.shared.ACTION_ADD_TO_LIST: day.map { .mealPlan(day: $0, openCart: true) }
        default: day.map { .mealPlan(day: $0, openCart: false) }
        }
        guard let route else { return }
        await MainActor.run { NotificationRoutes.shared.pending = route }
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

    /// Fetches the coming days of the plan and words the reminders again, which also asks for the
    /// next refresh while any reminder is on.
    private static func handleRefresh(_ task: BGAppRefreshTask) {
        let work = Task {
            let fetched = (try? await IosBackgroundServices.shared.refreshForReminders())?.boolValue ?? false
            task.setTaskCompleted(success: fetched)
        }
        task.expirationHandler = { work.cancel() }
    }
}
