import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        doInitKoinIos()
    }

    var body: some Scene {
        WindowGroup {
            ThemedRoot { RootView() }
        }
    }
}
