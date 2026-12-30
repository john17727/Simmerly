import SwiftUI
import Shared

/// Device-only settings the whole UI reads. Mirrors the OpenSimmerTheme parameters in theme/Theme.kt
/// and DeviceSettings: theme mode, accent, pure black and recipe text size.
///
/// It is `@Observable` and `OpenSimmerColor` reads it, so any view that uses a themed color
/// re-renders when the user changes the accent or pure black — no view has to pass it down.
@MainActor
@Observable
final class AppSettings {
    static let shared = AppSettings()

    var themeMode: ThemeMode = .System
    var pureBlack = false
    var accent: AccentColor = .Coral
    var recipeTextScale: CGFloat = 1
    var keepScreenOn = true
    var checkedToBottom = true
    var haptics = true
    /// How amounts are written (the Amounts setting); read when ingredient quantities are drawn.
    var amountFormat = AmountFormat(numbers: .Fractions, units: .Short, roundWhenScaled: true)

    /// Whether a printed recipe has its photo.
    var printPhoto = false

    func apply(_ settings: DeviceSettings) {
        themeMode = settings.themeMode
        pureBlack = settings.pureBlack
        accent = settings.accent
        recipeTextScale = CGFloat(settings.recipeTextSize.scale)
        keepScreenOn = settings.keepScreenOn
        checkedToBottom = settings.checkedToBottom
        haptics = settings.haptics
        amountFormat = settings.amountFormat
        printPhoto = settings.printPhoto
        UISegmentedControl.applyTheme()
    }

    var colorScheme: ColorScheme? {
        switch themeMode {
        case .System: return nil
        case .Light: return .light
        case .Dark: return .dark
        }
    }
}

/// An accent's seed colors, from theme/Accent.kt.
struct AccentPalette {
    let primary: Color
    let container: Color
    let onContainer: Color
}

extension AccentColor {
    var palette: AccentPalette {
        switch self {
        case .Coral: return AccentPalette(primary: OpenSimmerPalette.coral400, container: OpenSimmerPalette.coral100, onContainer: OpenSimmerPalette.coral900)
        case .Sage: return AccentPalette(primary: Color(hex: 0x5E9E74), container: Color(hex: 0xD4E8DA), onContainer: Color(hex: 0x1C3D2A))
        case .Ocean: return AccentPalette(primary: Color(hex: 0x3D7EA6), container: Color(hex: 0xCFE4F2), onContainer: Color(hex: 0x0B3550))
        case .Plum: return AccentPalette(primary: Color(hex: 0x9B5C8F), container: Color(hex: 0xF1D9EC), onContainer: Color(hex: 0x4A1D43))
        case .Saffron: return AccentPalette(primary: Color(hex: 0xD99A1E), container: Color(hex: 0xFBE8C0), onContainer: Color(hex: 0x5A3B00))
        }
    }

    var label: String {
        switch self {
        case .Coral: return String(localized: "Coral")
        case .Sage: return String(localized: "Sage")
        case .Ocean: return String(localized: "Ocean")
        case .Plum: return String(localized: "Plum")
        case .Saffron: return String(localized: "Saffron")
        }
    }
}
