import SwiftUI

/// A settings section: a small heading, its content, and an optional footnote under it. Mirrors
/// `SettingsSection` in profile/presentation/components/SettingsSections.kt.
struct SettingsSection<Content: View>: View {
    let heading: String
    var footnote: String? = nil
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(heading)
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 4)
                .accessibilityAddTraits(.isHeader)
            content
            if let footnote {
                Text(footnote)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
        }
    }
}

struct RadioOption<Value: Hashable>: Identifiable {
    let value: Value
    let label: String
    let sub: String
    /// Optional leading SF Symbol.
    var icon: String? = nil

    var id: Value { value }
}

/// A heading over a card of radio rows, the radio at the trailing edge. Mirrors `RadioSection`.
struct RadioSection<Value: Hashable>: View {
    let heading: String
    let options: [RadioOption<Value>]
    let selected: Value
    let onSelect: (Value) -> Void
    var footnote: String? = nil

    var body: some View {
        SettingsSection(heading: heading, footnote: footnote) {
            SettingsCard {
                ForEach(Array(options.enumerated()), id: \.element.id) { index, option in
                    if index > 0 { RowDivider() }
                    RadioRow(option: option, selected: option.value == selected) {
                        if option.value != selected { AppHaptics.tick() }
                        onSelect(option.value)
                    }
                }
            }
        }
    }
}

private struct RadioRow<Value: Hashable>: View {
    let option: RadioOption<Value>
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                if let icon = option.icon {
                    Image(systemName: icon)
                        .font(.system(size: 20))
                        .frame(width: 24)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                VStack(alignment: .leading, spacing: 0) {
                    Text(option.label)
                        .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    Text(option.sub)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                RadioIndicator(selected: selected)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? [.isSelected] : [])
    }
}

/// A Material-style radio dot, since iOS has no radio control.
struct RadioIndicator: View {
    let selected: Bool

    var body: some View {
        ZStack {
            Circle().strokeBorder(selected ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant, lineWidth: 2)
            if selected {
                Circle().fill(OpenSimmerColor.primary).padding(5)
            }
        }
        .frame(width: 20, height: 20)
        .accessibilityHidden(true)
    }
}
