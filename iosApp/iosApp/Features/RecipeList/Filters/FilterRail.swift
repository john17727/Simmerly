import Shared
import SwiftUI

/// Port of FilterRail.kt: the Filters button with its count, the Sort menu, the shortcuts, then a
/// chip per organizer group that opens its picker. Above it the offline note; below it, while
/// anything is filtered, "N of M recipes" with Save and Clear all.
struct FilterHeader: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onOpenSheet: (FilterSheetRoute) -> Void
    let onIngredientsOffline: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if state.offline { OfflineFiltersBanner() }
            FilterRail(state: state, onEvent: onEvent, onOpenSheet: onOpenSheet, onIngredientsOffline: onIngredientsOffline)
            if !state.filters.isEmpty {
                ResultLine(
                    resultCount: state.resultCount.map { Int($0) },
                    libraryCount: state.libraryCount.map { Int($0) },
                    onSave: { onOpenSheet(.save) },
                    onClearAll: { onEvent(RecipeListIntent.OnClearFilters.shared) }
                )
            }
        }
        .padding(.bottom, 4)
    }
}

struct FilterRail: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onOpenSheet: (FilterSheetRoute) -> Void
    let onIngredientsOffline: () -> Void
    /// Beside the library, where the Filters button is filled (WideFilters.kt) rather than outlined.
    var wide = false

    var body: some View {
        let filters = state.filters
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                FiltersButton(count: Int(filters.activeCount), filled: wide) { onOpenSheet(.filters) }
                SortMenu(state: state, onEvent: onEvent) {
                    RailChip(
                        label: FilterText.shared.sortChip(sort: state.query.sort).localized,
                        systemImage: "arrow.up.arrow.down",
                        dropdown: true,
                        toggles: false
                    )
                }
                Divider().overlay(OpenSimmerColor.outlineVariant).frame(height: 24)
                ForEach(state.shortcuts.shortcuts, id: \.key) { shortcut in
                    ShortcutChip(
                        shortcut: shortcut,
                        on: shortcut.isOnIn(filters: filters),
                        autoUpdate: state.shortcuts.autoUpdate,
                        onEvent: onEvent,
                        onEditAll: { onOpenSheet(.shortcuts) }
                    )
                }
                ForEach(OrganizerGroup.allCases, id: \.self) { group in
                    let disabled = group == .Foods && state.offline
                    Button {
                        if disabled { onIngredientsOffline() } else { onOpenSheet(.picker(group)) }
                    } label: {
                        RailChip(
                            label: state.groupChip(group: group).localized,
                            systemImage: disabled ? "icloud.slash" : group.systemImage,
                            selected: filters.filterFor(group: group).isActive,
                            dropdown: true,
                            enabled: !disabled
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 4)
        }
        .scrollClipDisabled()
    }
}

/// A shortcut: a tap turns its filter on or off; holding it says why it's there and offers to
/// pin, remove or edit them all, like the long-press sheet on Android.
private struct ShortcutChip: View {
    let shortcut: RecipeShortcut
    let on: Bool
    let autoUpdate: Bool
    let onEvent: (RecipeListIntent) -> Void
    let onEditAll: () -> Void

    var body: some View {
        Button {
            AppHaptics.toggle(!on)
            onEvent(RecipeListIntent.OnShortcutTapped(key: shortcut.key))
        } label: {
            RailChip(
                label: FilterText.shared.shortcut(shortcut: shortcut).localized,
                systemImage: on ? "checkmark" : shortcutSystemImage(shortcut.key),
                selected: on,
                highlighted: shortcut.isNew
            )
        }
        .buttonStyle(.plain)
        .contextMenu {
            Section(FilterText.shared.shortcutWhy(shortcut: shortcut, autoUpdate: autoUpdate).localized) {
                Button(
                    shortcut.pinned ? "Unpin" : "Pin so it always stays",
                    systemImage: shortcut.pinned ? "pin.slash" : "pin"
                ) {
                    onEvent(RecipeListIntent.OnShortcutPinToggled(key: shortcut.key, fromMenu: true))
                }
                Button("Remove from shortcuts", systemImage: "minus.circle", role: .destructive) {
                    onEvent(RecipeListIntent.OnShortcutRemoved(key: shortcut.key, fromMenu: true))
                }
                Button("Edit all shortcuts", systemImage: "slider.horizontal.3", action: onEditAll)
            }
        }
        .accessibilityHint("Touch and hold for shortcut options")
    }
}

/// The Sort chip's menu: the seven orders, then the chosen one's two directions, or Shuffle.
struct SortMenu<Label: View>: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    @ViewBuilder let label: () -> Label

    var body: some View {
        let sort = state.query.sort
        Menu {
            Picker("Sort by", selection: Binding(
                get: { sort.key },
                set: { onEvent(RecipeListIntent.OnSortPicked(key: $0)) }
            )) {
                ForEach(RecipeSortKey.allCases, id: \.self) { key in
                    SwiftUI.Label(FilterText.shared.sortLabel(key: key).localized, systemImage: key.systemImage).tag(key)
                }
            }
            let directions = FilterText.shared.sortDirections(key: sort.key).map(\.localized)
            if directions.isEmpty {
                Section("A new order every time you pull to refresh.") {
                    Button("Shuffle", systemImage: "shuffle") { onEvent(RecipeListIntent.OnShuffle.shared) }
                }
            } else {
                Picker("Order", selection: Binding(
                    get: { sort.reversed },
                    set: { onEvent(RecipeListIntent.OnSortDirectionPicked(reversed: $0)) }
                )) {
                    ForEach(Array(directions.enumerated()), id: \.offset) { index, direction in
                        Text(direction).tag(index == 1)
                    }
                }
                .pickerStyle(.inline)
            }
        } label: {
            label()
        }
        .menuActionDismissBehavior(.automatic)
        .accessibilityLabel("Sort, \(FilterText.shared.sortChip(sort: sort).localized)")
    }
}

struct FiltersButton: View {
    let count: Int
    var filled = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "line.3.horizontal.decrease")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(count > 0 ? OpenSimmerColor.onSecondaryContainer : OpenSimmerColor.onSurfaceVariant)
                .frame(width: 40, height: 40)
                .background(container, in: Circle())
                .overlay { if count == 0 && !filled { Circle().strokeBorder(OpenSimmerColor.outline, lineWidth: 1) } }
                .overlay(alignment: .topTrailing) {
                    if count > 0 {
                        Text("\(count)")
                            .font(OpenSimmerFont.labelSmall)
                            .foregroundStyle(OpenSimmerColor.onError)
                            .frame(minWidth: 16, minHeight: 16)
                            .background(OpenSimmerColor.error, in: Capsule())
                            .offset(x: 4, y: -2)
                    }
                }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(count > 0 ? "All filters, \(count) on" : "All filters")
    }

    private var container: Color {
        if count > 0 { return OpenSimmerColor.secondaryContainer }
        return filled ? OpenSimmerColor.surfaceContainerHigh : Color.clear
    }
}

/// A 32pt filter chip. `highlighted` is the ring on a shortcut that was just added.
struct RailChip: View {
    let label: String
    var systemImage: String? = nil
    var selected = false
    var dropdown = false
    var enabled = true
    var highlighted = false
    /// False for a chip that only opens something (Sort), so it isn't read as on or off.
    var toggles = true
    var height: CGFloat = 32

    var body: some View {
        HStack(spacing: 4) {
            if let systemImage {
                Image(systemName: systemImage).font(.system(size: 13, weight: .semibold))
            }
            Text(label).font(OpenSimmerFont.labelLarge).lineLimit(1)
            if dropdown {
                Image(systemName: "chevron.down").font(.system(size: 10, weight: .bold))
            }
        }
        .foregroundStyle(foreground)
        .padding(.leading, 10)
        .padding(.trailing, dropdown ? 8 : 12)
        .frame(height: height)
        .background(selected ? OpenSimmerColor.secondaryContainer : Color.clear, in: shape)
        .overlay { border }
        .contentShape(shape)
        .accessibilityElement(children: .combine)
        .accessibilityValue(accessibilityValue)
        .accessibilityAddTraits(toggles && selected ? .isSelected : [])
    }

    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: 8) }

    private var foreground: Color {
        if !enabled { return OpenSimmerColor.onSurface.opacity(0.38) }
        return selected ? OpenSimmerColor.onSecondaryContainer : OpenSimmerColor.onSurfaceVariant
    }

    @ViewBuilder private var border: some View {
        if highlighted {
            shape.strokeBorder(OpenSimmerColor.primary, lineWidth: 2)
        } else if !selected {
            shape.strokeBorder(enabled ? OpenSimmerColor.outline : OpenSimmerColor.outlineVariant, lineWidth: 1)
        }
    }

    private var accessibilityValue: String {
        if !enabled { return String(localized: "Unavailable offline") }
        guard toggles else { return "" }
        return selected ? String(localized: "On") : String(localized: "Off")
    }
}

struct ResultLine: View {
    let resultCount: Int?
    let libraryCount: Int?
    let onSave: () -> Void
    let onClearAll: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            Text(text)
                .font(resultCount == nil ? OpenSimmerFont.bodyMedium : OpenSimmerFont.bodyMedium.weight(.medium))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .contentTransition(.numericText())
            Spacer()
            Button("Save", systemImage: "bookmark", action: onSave)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.primary)
                .padding(.horizontal, 8)
            Button("Clear all", action: onClearAll)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.primary)
                .padding(.horizontal, 8)
        }
        .buttonStyle(.borderless)
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .frame(minHeight: 36)
    }

    private var text: String {
        guard let resultCount else { return String(localized: "Counting…") }
        guard let libraryCount else { return String(localized: "\(resultCount) recipes") }
        return String(localized: "\(resultCount) of \(libraryCount) recipes")
    }
}

struct OfflineFiltersBanner: View {
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "icloud.slash")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Text("You’re offline. Filters work on the recipes saved on this device. Ingredients come back when you reconnect.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
        .padding(.horizontal, 16)
    }
}

// MARK: - Icons (FilterIcons.kt, as SF Symbols)

extension OrganizerGroup {
    var systemImage: String {
        switch self {
        case .Categories: "square.grid.2x2"
        case .Foods: "carrot"
        case .Tags: "tag"
        case .Tools: "frying.pan"
        }
    }
}

extension RecipeSortKey {
    var systemImage: String {
        switch self {
        case .DateAdded: "clock.arrow.circlepath"
        case .Name: "textformat"
        case .Rating: "star"
        case .TotalTime: "timer"
        case .LastMade: "fork.knife"
        case .LastEdited: "square.and.pencil"
        case .Random: "dice"
        }
    }
}

func shortcutSystemImage(_ key: String) -> String {
    switch key {
    case ShortcutKeys.shared.FAVORITES: "heart"
    case ShortcutKeys.shared.QUICK: "timer"
    case ShortcutKeys.shared.NOT_LATELY: "fork.knife"
    case ShortcutKeys.shared.TOP_RATED: "star"
    default:
        OrganizerGroup.allCases.first { key.hasPrefix("\(String(describing: $0)):") }?.systemImage ?? "bolt"
    }
}
