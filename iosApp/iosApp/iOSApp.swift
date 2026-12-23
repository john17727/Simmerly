import SwiftUI
import Shared

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        di.initKoinIos()
    }

    var body: some Scene {
        WindowGroup {
            ThemedRoot { RootView() }
        }
        .onChange(of: scenePhase) { _, phase in
            // Days may have passed since the reminders were last worded.
            if phase == .active {
                IosBackgroundServices.shared.onForeground()
                NotificationRoutes.shared.takeShareRequest()
            }
        }
    }
}
