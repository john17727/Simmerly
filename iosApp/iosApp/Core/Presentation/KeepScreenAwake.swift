import SwiftUI
import UIKit

/// Keeps the device from auto-locking while a view is on screen. iOS counterpart to
/// core/presentation/KeepScreenOn.kt, which has no iOS `actual` since `:sharedUI` has no iOS
/// target. Recipe details and Cook Mode use it. Does nothing when the user turned off "Keep
/// screen on while cooking" in Profile.
///
/// `isIdleTimerDisabled` is one global flag while several screens can hold it at once (Cook Mode
/// opens over recipe details), so holders are counted and the flag only clears when the last one
/// disappears.
@MainActor
private enum ScreenAwakeHolders {
    static var count = 0

    static func acquire() {
        count += 1
        UIApplication.shared.isIdleTimerDisabled = AppSettings.shared.keepScreenOn
    }

    static func release() {
        count = max(0, count - 1)
        if count == 0 { UIApplication.shared.isIdleTimerDisabled = false }
    }
}

private struct KeepScreenAwakeModifier: ViewModifier {
    @State private var holding = false

    func body(content: Content) -> some View {
        content
            .onAppear {
                guard !holding else { return }
                holding = true
                ScreenAwakeHolders.acquire()
            }
            .onDisappear {
                guard holding else { return }
                holding = false
                ScreenAwakeHolders.release()
            }
    }
}

extension View {
    /// Prevents the screen from dimming/locking while this view is visible — mirrors Compose's
    /// `KeepScreenOnWhileCooking()`.
    func keepsScreenAwake() -> some View {
        modifier(KeepScreenAwakeModifier())
    }
}
