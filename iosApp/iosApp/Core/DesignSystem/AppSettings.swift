import SwiftUI
import Shared

/// Device-only settings the whole UI reads. Mirrors the SimmerlyTheme parameters in theme/Theme.kt
/// and DeviceSettings: theme mode, accent, pure black and recipe text size.
///
/// It is `@Observable` and `SimmerlyColor` reads it, so any view that uses a themed color
/// re-renders when the user changes the accent or pure black — no view has to pass it down.
@Observable
final class AppSettings {
    static let shared = AppSettings()

    var themeMode: ThemeMode = .system
    var pureBlack = false
    var accent: AccentColor = .coral
    var recipeTextScale: CGFloat = 1
    var keepScreenOn = true
    var checkedToBottom = true
    var wifiOnlyPhotos = true
    var haptics = true
    /// How amounts are written (the Amounts setting); read when ingredient quantities are drawn.
    var amountFormat = AmountFormat()

    func apply(_ settings: DeviceSettings) {
        themeMode = settings.themeMode
        pureBlack = settings.pureBlack
        accent = settings.accent
        recipeTextScale = CGFloat(settings.recipeTextSize.scale)
        keepScreenOn = settings.keepScreenOn
        checkedToBottom = settings.checkedToBottom
        wifiOnlyPhotos = settings.wifiOnlyPhotos
        haptics = settings.haptics
        amountFormat = settings.amountFormat
    }

    var colorScheme: ColorScheme? {
        switch themeMode {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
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
        case .coral: return AccentPalette(primary: SimmerlyPalette.coral400, container: SimmerlyPalette.coral100, onContainer: SimmerlyPalette.coral900)
        case .sage: return AccentPalette(primary: Color(hex: 0x5E9E74), container: Color(hex: 0xD4E8DA), onContainer: Color(hex: 0x1C3D2A))
        case .ocean: return AccentPalette(primary: Color(hex: 0x3D7EA6), container: Color(hex: 0xCFE4F2), onContainer: Color(hex: 0x0B3550))
        case .plum: return AccentPalette(primary: Color(hex: 0x9B5C8F), container: Color(hex: 0xF1D9EC), onContainer: Color(hex: 0x4A1D43))
        case .saffron: return AccentPalette(primary: Color(hex: 0xD99A1E), container: Color(hex: 0xFBE8C0), onContainer: Color(hex: 0x5A3B00))
        }
    }

    var label: String {
        switch self {
        case .coral: return String(localized: "Coral")
        case .sage: return String(localized: "Sage")
        case .ocean: return String(localized: "Ocean")
        case .plum: return String(localized: "Plum")
        case .saffron: return String(localized: "Saffron")
        }
    }
}
