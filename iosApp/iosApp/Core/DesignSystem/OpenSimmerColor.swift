import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1
        )
    }

    init(light: Color, dark: Color) {
        self.init(UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(dark) : UIColor(light)
        })
    }
}

/// Raw design tokens, ported from theme/Color.kt. Prefer `OpenSimmerColor`'s semantic roles in views.
enum OpenSimmerPalette {
    // Coral — coral salmon
    static let coral50 = Color(hex: 0xFFF0EE)
    static let coral100 = Color(hex: 0xFFD8D3)
    static let coral200 = Color(hex: 0xFFB3A7)
    static let coral400 = Color(hex: 0xFF7C6A)
    static let coral600 = Color(hex: 0xE04437)
    static let coral700 = Color(hex: 0xC42E22)
    static let coral900 = Color(hex: 0x75130D)

    // Neutral — steel cool
    static let neutral0 = Color(hex: 0xFFFFFF)
    static let neutral50 = Color(hex: 0xF9F9FA)
    static let neutral100 = Color(hex: 0xF2F2F4)
    static let neutral200 = Color(hex: 0xE2E3E6)
    static let neutral300 = Color(hex: 0xC8C9CE)
    static let neutral400 = Color(hex: 0xA8AAB0)
    static let neutral500 = Color(hex: 0x828590)
    static let neutral600 = Color(hex: 0x5F6269)
    static let neutral700 = Color(hex: 0x404347)
    static let neutral800 = Color(hex: 0x282A2E)
    static let neutral900 = Color(hex: 0x17191C)
    static let black = Color(hex: 0x000000)

    // Tertiary — Herb Sage
    static let herbSageSubtle = Color(hex: 0xEDF3EF)
    static let herbSageLight = Color(hex: 0xAECDB7)
    static let herbSage = Color(hex: 0x5E9E74)
    static let herbSageDark = Color(hex: 0x366B4A)
    static let herbSageDeep = Color(hex: 0x1C3D2A)

    // Error
    static let errorSubtle = Color(hex: 0xFDECEA)
    static let errorRed = Color(hex: 0xD93025)
    static let errorDark = Color(hex: 0x9B1C14)
    static let errorDarkPrimary = Color(hex: 0xFFB4AB)
    static let errorDarkOn = Color(hex: 0x690005)
    static let errorDarkContainer = Color(hex: 0x93000A)
}

/// Semantic color roles, mirroring the Material 3 light/dark schemes in theme/Color.kt.
/// Each role switches automatically with the system appearance. The accent and pure-black roles
/// read `AppSettings`, so they are main-actor like the views that use them; the rest are constants.
enum OpenSimmerColor {
    // The accent roles follow the user's accent choice (Appearance), like ColorScheme.withAccent.
    @MainActor private static var accent: AccentPalette? {
        let accent = AppSettings.shared.accent
        return accent == .Coral ? nil : accent.palette
    }

    @MainActor static var primary: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral400, dark: OpenSimmerPalette.coral200) }
        return Color(light: p.primary, dark: p.primary)
    }
    @MainActor static var onPrimary: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.neutral0, dark: OpenSimmerPalette.coral900) }
        return Color(light: OpenSimmerPalette.neutral0, dark: p.onContainer)
    }
    @MainActor static var primaryContainer: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral100, dark: OpenSimmerPalette.coral600) }
        return Color(light: p.container, dark: p.onContainer)
    }
    @MainActor static var onPrimaryContainer: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral900, dark: OpenSimmerPalette.coral100) }
        return Color(light: p.onContainer, dark: p.container)
    }

    @MainActor static var secondary: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral600, dark: OpenSimmerPalette.coral100) }
        return Color(light: p.primary, dark: p.container)
    }
    @MainActor static var onSecondary: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.neutral0, dark: OpenSimmerPalette.coral900) }
        return Color(light: OpenSimmerPalette.neutral0, dark: p.onContainer)
    }
    @MainActor static var secondaryContainer: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral100, dark: OpenSimmerPalette.coral700) }
        return Color(light: p.container, dark: p.onContainer)
    }
    @MainActor static var onSecondaryContainer: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral600, dark: OpenSimmerPalette.coral200) }
        return Color(light: p.onContainer, dark: p.container)
    }

    static let tertiary = Color(light: OpenSimmerPalette.herbSage, dark: OpenSimmerPalette.herbSageLight)
    static let onTertiary = Color(light: OpenSimmerPalette.neutral0, dark: OpenSimmerPalette.herbSageDeep)
    static let tertiaryContainer = Color(light: OpenSimmerPalette.herbSageSubtle, dark: OpenSimmerPalette.herbSageDark)
    static let onTertiaryContainer = Color(light: OpenSimmerPalette.herbSageDeep, dark: OpenSimmerPalette.herbSageSubtle)

    static let error = Color(light: OpenSimmerPalette.errorRed, dark: OpenSimmerPalette.errorDarkPrimary)
    static let onError = Color(light: OpenSimmerPalette.neutral0, dark: OpenSimmerPalette.errorDarkOn)
    static let errorContainer = Color(light: OpenSimmerPalette.errorSubtle, dark: OpenSimmerPalette.errorDarkContainer)
    static let onErrorContainer = Color(light: OpenSimmerPalette.errorDark, dark: OpenSimmerPalette.errorSubtle)

    @MainActor private static var pureBlack: Bool { AppSettings.shared.pureBlack }

    @MainActor static var background: Color { Color(light: OpenSimmerPalette.neutral0, dark: pureBlack ? OpenSimmerPalette.black : OpenSimmerPalette.neutral900) }
    static let onBackground = Color(light: OpenSimmerPalette.neutral900, dark: OpenSimmerPalette.neutral100)

    @MainActor static var surface: Color { Color(light: OpenSimmerPalette.neutral0, dark: pureBlack ? OpenSimmerPalette.black : OpenSimmerPalette.neutral900) }
    static let onSurface = Color(light: OpenSimmerPalette.neutral900, dark: OpenSimmerPalette.neutral100)
    static let onSurfaceVariant = Color(light: OpenSimmerPalette.neutral600, dark: OpenSimmerPalette.neutral300)

    @MainActor static var surfaceContainerLow: Color { Color(light: OpenSimmerPalette.neutral50, dark: pureBlack ? Color(hex: 0x121314) : OpenSimmerPalette.neutral800) }
    @MainActor static var surfaceContainer: Color { Color(light: OpenSimmerPalette.neutral100, dark: pureBlack ? Color(hex: 0x1B1D20) : OpenSimmerPalette.neutral700) }
    static let surfaceContainerHigh = Color(light: OpenSimmerPalette.neutral200, dark: OpenSimmerPalette.neutral600)
    static let surfaceContainerHighest = Color(light: OpenSimmerPalette.neutral300, dark: OpenSimmerPalette.neutral500)

    static let outline = Color(light: OpenSimmerPalette.neutral400, dark: OpenSimmerPalette.neutral400)
    static let outlineVariant = Color(light: OpenSimmerPalette.neutral200, dark: OpenSimmerPalette.neutral700)

    static let inverseSurface = Color(light: OpenSimmerPalette.neutral800, dark: OpenSimmerPalette.neutral100)
    static let inverseOnSurface = Color(light: OpenSimmerPalette.neutral50, dark: OpenSimmerPalette.neutral900)
    @MainActor static var inversePrimary: Color {
        guard let p = accent else { return Color(light: OpenSimmerPalette.coral200, dark: OpenSimmerPalette.coral400) }
        return Color(light: p.container, dark: p.primary)
    }
}

/// For what needs a look: the theme has no warning colour. The same amber as theme/Amber.kt.
enum OpenSimmerAmber {
    static let container = Color(light: Color(hex: 0xFFF3D6), dark: Color(hex: 0x4A3800))
    static let content = Color(light: Color(hex: 0x5C3D00), dark: Color(hex: 0xFFDEA6))
}
