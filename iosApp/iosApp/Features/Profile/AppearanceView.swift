import SwiftUI
import Shared

/// Theme, color and recipe text settings with a live preview. Mirrors
/// profile/presentation/AppearanceScreen.kt; dynamic color is Android-only so it has no row here.
struct AppearanceView: View {
    let model: AppearanceModel
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let settings = model.settings
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                RecipePreview()

                group("Theme") {
                    Picker("Theme", selection: Binding(get: { settings.themeMode }, set: { model.selectTheme($0) }).tickOnChange()) {
                        Label("System", systemImage: "circle.lefthalf.filled").tag(ThemeMode.System)
                        Label("Light", systemImage: "sun.max").tag(ThemeMode.Light)
                        Label("Dark", systemImage: "moon").tag(ThemeMode.Dark)
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                    Text(themeNote(settings.themeMode))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    SettingsCard {
                        SwitchRow(
                            icon: "circle.lefthalf.striped.horizontal",
                            title: String(localized: "Pure black dark theme"),
                            subtitle: String(localized: "Easier on OLED screens at night"),
                            isOn: Binding(get: { settings.pureBlack }, set: { model.setPureBlack($0) }),
                            enabled: colorScheme == .dark
                        )
                    }
                }

                group("Color") {
                    Text("Accent")
                        .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        .padding(.horizontal, 16)
                    HStack(spacing: 8) {
                        ForEach(AccentColor.allCases, id: \.self) { accent in
                            AccentSwatch(accent: accent, selected: settings.accent == accent) {
                                if settings.accent != accent { AppHaptics.tick() }
                                model.selectAccent(accent)
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                }

                group("Recipe text") {
                    TextSizeSlider(selected: settings.recipeTextSize, onSelect: model.selectTextSize)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Appearance")
        .navigationBarTitleDisplayMode(.large)
    }

    private func group<Content: View>(_ title: LocalizedStringKey, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            content()
        }
    }

    private func themeNote(_ mode: ThemeMode) -> String {
        switch mode {
        case .System: return String(localized: "Follows your device.")
        case .Light: return String(localized: "Always light, even at night.")
        case .Dark: return String(localized: "Always dark, even during the day.")
        }
    }
}

private struct AccentSwatch: View {
    let accent: AccentColor
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Circle()
                    .fill(accent.palette.primary)
                    .frame(width: 40, height: 40)
                    .overlay {
                        if selected {
                            Image(systemName: "checkmark").font(.system(size: 16, weight: .bold)).foregroundStyle(.white)
                        }
                    }
                Text(accent.label)
                    .font(OpenSimmerFont.labelSmall.weight(selected ? .semibold : .regular))
                    .foregroundStyle(selected ? OpenSimmerColor.onSurface : OpenSimmerColor.onSurfaceVariant)
            }
            .frame(width: 56)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct TextSizeSlider: View {
    let selected: RecipeTextSize
    let onSelect: (RecipeTextSize) -> Void

    private var sizes: [RecipeTextSize] { Array(RecipeTextSize.allCases) }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Size").font(OpenSimmerFont.bodyLarge.weight(.medium))
                Spacer()
                Text(label(selected)).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            HStack(spacing: 12) {
                Text("A").font(.system(size: 13)).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Slider(
                    value: Binding(
                        get: { Double(sizes.firstIndex(of: selected) ?? 0) },
                        set: {
                            let size = sizes[min(max(Int($0.rounded()), 0), sizes.count - 1)]
                            if size != selected { AppHaptics.tick() }
                            onSelect(size)
                        }
                    ),
                    in: 0...Double(sizes.count - 1),
                    step: 1
                )
                Text("A").font(.system(size: 22)).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            Text("Changes ingredients and steps only. The rest of the app follows your device’s font size.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .padding(.horizontal, 16)
    }

    private func label(_ size: RecipeTextSize) -> String {
        switch size {
        case .Small: return String(localized: "Small")
        case .Default: return String(localized: "Default")
        case .Large: return String(localized: "Large")
        case .ExtraLarge: return String(localized: "Extra large")
        }
    }
}

/// A sample recipe card on the preview stage that restyles live as the settings change.
private struct RecipePreview: View {
    var body: some View {
        PreviewStage(caption: String(localized: "Preview"), cardSpacing: 12) {
            HStack(spacing: 12) {
                Image("recipe_1")
                    .resizable()
                    .scaledToFill()
                    .frame(width: 72, height: 72)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                VStack(alignment: .leading, spacing: 4) {
                    Text("Sheet Pan Chicken and Roasted Carrots").font(OpenSimmerFont.titleMedium)
                    HStack(spacing: 0) {
                        ForEach(0..<5, id: \.self) { _ in
                            Image(systemName: "star.fill").font(.system(size: 13)).foregroundStyle(OpenSimmerColor.primary)
                        }
                    }
                }
            }
            Text("Roast at 425°F until the carrots are tender and the chicken reaches 165°F, about 25 minutes.")
                .font(OpenSimmerFont.recipeBodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            HStack(spacing: 8) {
                pill("fork.knife", String(localized: "Dinner"), filled: false)
                pill("play.fill", String(localized: "Start cooking"), filled: true)
            }
        }
    }

    private func pill(_ icon: String, _ label: String, filled: Bool) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon).font(.system(size: 13))
            Text(label).font(OpenSimmerFont.labelLarge)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .foregroundStyle(filled ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurfaceVariant)
        .background(filled ? OpenSimmerColor.primary : Color.clear, in: Capsule())
        .overlay { if !filled { Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1) } }
    }
}
