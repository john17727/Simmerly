import SwiftUI
import UIKit

// System chrome in the app's colours. Forms, lists, buttons and empty states otherwise bring iOS's
// own greys, which have no counterpart in theme/Color.kt.

/// Where a list sits, which decides its colours the way the Compose containers do.
enum ListSurface {
    /// A whole screen: `surface`, with the rows as `surfaceContainerLow` cards.
    case screen
    /// A sheet or the library's side pane: `surfaceContainerLow` (ModalBottomSheet's own colour),
    /// with the rows as `surfaceContainer` cards.
    case sheet

    @MainActor var background: Color {
        switch self {
        case .screen: OpenSimmerColor.surface
        case .sheet: OpenSimmerColor.surfaceContainerLow
        }
    }

    @MainActor var row: Color {
        switch self {
        case .screen: OpenSimmerColor.surfaceContainerLow
        case .sheet: OpenSimmerColor.surfaceContainer
        }
    }

    /// `outlineVariant` is the same grey as a sheet's rows in the dark scheme, so those take a step up.
    @MainActor var separator: Color {
        switch self {
        case .screen: OpenSimmerColor.outlineVariant
        case .sheet: OpenSimmerColor.surfaceContainerHigh
        }
    }
}

/// A `Form` in the app's colours. A row that sets its own `listRowBackground` keeps it.
struct ThemedForm<Content: View>: View {
    var surface: ListSurface = .sheet
    @ViewBuilder let content: () -> Content

    var body: some View {
        Form { ThemedRows(surface: surface, content: content) }
            .themedListBackground(surface)
    }
}

/// A `List` in the app's colours. See `ThemedForm`.
struct ThemedList<Content: View>: View {
    var surface: ListSurface = .sheet
    @ViewBuilder let content: () -> Content

    var body: some View {
        List { ThemedRows(surface: surface, content: content) }
            .themedListBackground(surface)
    }
}

private struct ThemedRows<Content: View>: View {
    let surface: ListSurface
    let content: () -> Content

    var body: some View {
        Group(content: content)
            .listRowBackground(surface.row)
            .listRowSeparatorTint(surface.separator)
    }
}

extension View {
    /// Swaps a list's system background for the app's.
    func themedListBackground(_ surface: ListSurface) -> some View {
        scrollContentBackground(.hidden)
            .background(surface.background.ignoresSafeArea())
    }

    /// Material's FilledTonalButton: `secondaryContainer`, or the colours given.
    func tonalButton(container: Color? = nil, content: Color? = nil) -> some View {
        modifier(ThemedButton(
            container: container ?? OpenSimmerColor.secondaryContainer,
            content: content ?? OpenSimmerColor.onSecondaryContainer
        ))
    }

    /// Material's filled Button: `primary`, or the colours given.
    func filledButton(container: Color? = nil, content: Color? = nil) -> some View {
        modifier(ThemedButton(
            container: container ?? OpenSimmerColor.primary,
            content: content ?? OpenSimmerColor.onPrimary
        ))
    }

    /// The glass counterpart of `filledButton`, for buttons that float over content.
    func glassFilledButton() -> some View { modifier(GlassFilledButton()) }

    /// Material's FilterChip: `primaryContainer` when selected, outlined otherwise.
    @ViewBuilder func filterChipButton(selected: Bool) -> some View {
        if selected {
            tonalButton(container: OpenSimmerColor.primaryContainer, content: OpenSimmerColor.onPrimaryContainer)
        } else {
            outlinedButton(content: OpenSimmerColor.onSurfaceVariant)
        }
    }

    /// Material's OutlinedButton.
    func outlinedButton(content: Color? = nil, border: Color? = nil) -> some View {
        modifier(OutlinedButtonModifier(
            content: content ?? OpenSimmerColor.primary,
            border: border ?? OpenSimmerColor.outlineVariant
        ))
    }
}

/// The system's prominent button, for its metrics and press states, in a container's colours.
/// Apply `.disabled` after it, so it can dim its text.
private struct ThemedButton: ViewModifier {
    let container: Color
    let content: Color
    @Environment(\.isEnabled) private var isEnabled

    func body(content view: Content) -> some View {
        view
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .tint(container)
            .foregroundStyle(isEnabled ? content : OpenSimmerColor.onSurface.opacity(0.38))
    }
}

private struct GlassFilledButton: ViewModifier {
    @Environment(\.isEnabled) private var isEnabled

    func body(content: Content) -> some View {
        content
            .buttonStyle(.glassProminent)
            .tint(OpenSimmerColor.primary)
            .foregroundStyle(isEnabled ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurface.opacity(0.38))
    }
}

private struct OutlinedButtonModifier: ViewModifier {
    let content: Color
    let border: Color

    func body(content view: Content) -> some View {
        view.buttonStyle(OutlinedButtonStyle(content: content, border: border))
    }
}

/// The system has no outlined button, and a clear tint on its own ones turns grey when disabled, so
/// this draws one with the metrics of `.bordered`.
private struct OutlinedButtonStyle: ButtonStyle {
    let content: Color
    let border: Color
    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.controlSize) private var controlSize

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(isEnabled ? content : OpenSimmerColor.onSurface.opacity(0.38))
            .padding(.horizontal, horizontalPadding)
            .frame(minHeight: minHeight)
            .overlay { Capsule().strokeBorder(border, lineWidth: 1) }
            .contentShape(Capsule())
            .opacity(configuration.isPressed ? 0.6 : 1)
    }

    private var minHeight: CGFloat {
        switch controlSize {
        case .mini, .small: 28
        case .large, .extraLarge: 50
        default: 34
        }
    }

    private var horizontalPadding: CGFloat {
        switch controlSize {
        case .mini, .small: 10
        case .large, .extraLarge: 20
        default: 12
        }
    }
}

extension Section where Parent == ThemedSectionTitle, Content: View, Footer == EmptyView {
    /// A titled section, its title in `onSurfaceVariant` rather than the system's grey.
    init(themed title: LocalizedStringKey, @ViewBuilder content: () -> Content) {
        let title = Text(title)
        self.init(content: content, header: { ThemedSectionTitle(title: title) })
    }
}

struct ThemedSectionTitle: View {
    let title: Text

    var body: some View {
        title.foregroundStyle(OpenSimmerColor.onSurfaceVariant)
    }
}

/// The label of a `ContentUnavailableView`, coloured like LibraryDetailPlaceholder.kt.
struct EmptyStateLabel: View {
    let title: Text
    let systemImage: String
    var iconColor: Color?

    init(_ title: LocalizedStringKey, systemImage: String, iconColor: Color? = nil) {
        self.init(Text(title), systemImage: systemImage, iconColor: iconColor)
    }

    init(_ title: Text, systemImage: String, iconColor: Color? = nil) {
        self.title = title
        self.systemImage = systemImage
        self.iconColor = iconColor
    }

    var body: some View {
        Label {
            title.foregroundStyle(OpenSimmerColor.onSurface)
        } icon: {
            Image(systemName: systemImage).foregroundStyle(iconColor ?? OpenSimmerColor.outlineVariant)
        }
    }
}

extension UISegmentedControl {
    /// Segmented pickers in the colours of Material's ToggleButton, which the Compose screens use for
    /// the same choices. UIKit only takes these as defaults for controls made later, so this runs again
    /// when the accent changes.
    @MainActor static func applyTheme() {
        let control = UISegmentedControl.appearance()
        control.selectedSegmentTintColor = UIColor(OpenSimmerColor.primary)
        control.backgroundColor = UIColor(OpenSimmerColor.surfaceContainer)
        control.setTitleTextAttributes([.foregroundColor: UIColor(OpenSimmerColor.onSurfaceVariant)], for: .normal)
        control.setTitleTextAttributes([.foregroundColor: UIColor(OpenSimmerColor.onPrimary)], for: .selected)
    }
}
