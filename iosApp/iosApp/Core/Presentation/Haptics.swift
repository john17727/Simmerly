import SwiftUI
import UIKit

/// The app's haptic vocabulary, the iOS counterpart to `AppHaptics` in core/presentation/Haptics.kt,
/// so every screen buzzes the same way for the same kind of action and all of it goes quiet when
/// the user turns off "Haptic feedback" in Profile.
///
/// Call it where the user acts (a tap, a toggle's setter, an intent), not from state changes, so a
/// sync that checks an item on another device doesn't buzz this one.
@MainActor
enum AppHaptics {
    /// A switch, checkbox or chip changed; `on` is its new value.
    static func toggle(_ on: Bool) {
        guard AppSettings.shared.haptics else { return }
        UIImpactFeedbackGenerator(style: on ? .medium : .light).impactOccurred()
    }

    /// A small step: a segmented choice, a stepper, the next cook step.
    static func tick() {
        guard AppSettings.shared.haptics else { return }
        UISelectionFeedbackGenerator().selectionChanged()
    }

    /// Something finished or went through, e.g. a timer ran out or "Check all".
    static func confirm() {
        guard AppSettings.shared.haptics else { return }
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }
}

extension Binding where Value: Equatable {
    /// Ticks when the user picks a different value, for segmented pickers and radio groups.
    @MainActor
    func tickOnChange() -> Binding<Value> {
        Binding(
            get: { wrappedValue },
            set: { newValue in
                if newValue != wrappedValue { AppHaptics.tick() }
                wrappedValue = newValue
            }
        )
    }
}

extension Binding where Value == Bool {
    /// Buzzes on with the new value when the user flips a switch.
    @MainActor
    func toggleHaptic() -> Binding<Bool> {
        Binding(
            get: { wrappedValue },
            set: { newValue in
                if newValue != wrappedValue { AppHaptics.toggle(newValue) }
                wrappedValue = newValue
            }
        )
    }
}
