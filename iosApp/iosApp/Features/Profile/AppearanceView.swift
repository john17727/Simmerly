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
                    Picker("Theme", selection: Binding(get: { settings.themeMode }, set: model.selectTheme)) {
                        Label("System", systemImage: "circle.lefthalf.filled").tag(ThemeMode.system)
                        Label("Light", systemImage: "sun.max").tag(ThemeMode.light)
                        Label("Dark", systemImage: "moon").tag(ThemeMode.dark)
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                    Text(themeNote(settings.themeMode))
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    SettingsCard {
                        SwitchRow(
                            icon: "circle.lefthalf.striped.horizontal",
                            title: String(localized: "Pure black dark theme"),
                            subtitle: String(localized: "Easier on OLED screens at night"),
                            isOn: Binding(get: { settings.pureBlack }, set: model.setPureBlack),
                            enabled: colorScheme == .dark
                        )
                    }
                }

                group("Color") {
                    Text("Accent")
                        .font(SimmerlyFont.bodyLarge.weight(.medium))
                        .padding(.horizontal, 16)
                    HStack(spacing: 8) {
                        ForEach(AccentColor.allCases, id: \.self) { accent in
                            AccentSwatch(accent: accent, selected: settings.accent == accent) {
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
        .background(SimmerlyColor.background)
        .navigationTitle("Appearance")
        .navigationBarTitleDisplayMode(.large)
    }

    private func group<Content: View>(_ title: LocalizedStringKey, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(SimmerlyFont.titleSmall)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            content()
        }
    }

    private func themeNote(_ mode: ThemeMode) -> String {
        switch mode {
        case .system: return String(localized: "Follows your device.")
        case .light: return String(localized: "Always light, even at night.")
        case .dark: return String(localized: "Always dark, even during the day.")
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
                    .font(SimmerlyFont.labelSmall.weight(selected ? .semibold : .regular))
                    .foregroundStyle(selected ? SimmerlyColor.onSurface : SimmerlyColor.onSurfaceVariant)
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
                Text("Size").font(SimmerlyFont.bodyLarge.weight(.medium))
                Spacer()
                Text(label(selected)).font(SimmerlyFont.bodyMedium).foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            HStack(spacing: 12) {
                Text("A").font(.system(size: 13)).foregroundStyle(SimmerlyColor.onSurfaceVariant)
                Slider(
                    value: Binding(
                        get: { Double(selected.ordinal) },
                        set: { onSelect(sizes[min(max(Int($0.rounded()), 0), sizes.count - 1)]) }
                    ),
                    in: 0...Double(sizes.count - 1),
                    step: 1
                )
                Text("A").font(.system(size: 22)).foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            Text("Changes ingredients and steps only. The rest of the app follows your device’s font size.")
                .font(SimmerlyFont.bodySmall)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
        }
        .padding(.horizontal, 16)
    }

    private func label(_ size: RecipeTextSize) -> String {
        // Matched by position (Small, Default, Large, Extra large) because the Kotlin name `Default`
        // is renamed by the Swift export.
        switch size.ordinal {
        case 0: return String(localized: "Small")
        case 1: return String(localized: "Default")
        case 2: return String(localized: "Large")
        default: return String(localized: "Extra large")
        }
    }
}

/// A sample recipe card that restyles live as the settings change.
private struct RecipePreview: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image("recipe_1")
                    .resizable()
                    .scaledToFill()
                    .frame(width: 72, height: 72)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                VStack(alignment: .leading, spacing: 4) {
                    Text("Sheet Pan Chicken and Roasted Carrots").font(SimmerlyFont.titleMedium)
                    HStack(spacing: 0) {
                        ForEach(0..<5, id: \.self) { _ in
                            Image(systemName: "star.fill").font(.system(size: 13)).foregroundStyle(SimmerlyColor.primary)
                        }
                    }
                }
            }
            Text("Roast at 425°F until the carrots are tender and the chicken reaches 165°F, about 25 minutes.")
                .font(SimmerlyFont.recipeBodyMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            HStack(spacing: 8) {
                pill("fork.knife", String(localized: "Dinner"), filled: false)
                pill("play.fill", String(localized: "Start cooking"), filled: true)
            }
            Text("Preview")
                .font(SimmerlyFont.labelMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }

    private func pill(_ icon: String, _ label: String, filled: Bool) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon).font(.system(size: 13))
            Text(label).font(SimmerlyFont.labelLarge)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .foregroundStyle(filled ? SimmerlyColor.onPrimary : SimmerlyColor.onSurfaceVariant)
        .background(filled ? SimmerlyColor.primary : Color.clear, in: Capsule())
        .overlay { if !filled { Capsule().strokeBorder(SimmerlyColor.outline, lineWidth: 1) } }
    }
}
