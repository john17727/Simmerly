import Shared
import SwiftUI

/// Shortcuts (ShortcutsList in PickerAndShortcutSheets.kt): the row in order, pin or remove each,
/// add back a built-in one, the automatic-updates switch and Reset.
struct ShortcutsList: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void

    private static let builtIn = [
        ShortcutKeys.shared.FAVORITES, ShortcutKeys.shared.QUICK,
        ShortcutKeys.shared.NOT_LATELY, ShortcutKeys.shared.TOP_RATED,
    ]

    var body: some View {
        let settings = state.shortcuts
        let missing = Self.builtIn.filter { key in !settings.shortcuts.contains { $0.key == key } }
        ThemedList {
            Section {
                ForEach(settings.shortcuts, id: \.key) { shortcut in
                    row(shortcut)
                }
            } header: {
                Text("In your row · \(settings.shortcuts.count) of \(ShortcutKeys.shared.MAX)")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            } footer: {
                Text("The chips next to Sort. OpenSimmer adds filters you keep using and drops ones you stop tapping. Pin one to keep it no matter what.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            if !missing.isEmpty {
                Section {
                    ForEach(missing, id: \.self) { key in
                        let shortcut = RecipeShortcut(key: key, label: nil, pinned: true, isNew: false, lastUsedDay: nil)
                        HStack {
                            Label(FilterText.shared.shortcut(shortcut: shortcut).localized, systemImage: shortcutSystemImage(key))
                            Spacer()
                            Button {
                                onEvent(RecipeListIntent.OnShortcutRestored(index: Int32(settings.shortcuts.count), shortcut: shortcut))
                            } label: {
                                Image(systemName: "plus.circle.fill").font(.title3)
                            }
                            .buttonStyle(.borderless)
                            .disabled(settings.isFull)
                            .accessibilityLabel("Add \(FilterText.shared.shortcut(shortcut: shortcut).localized)")
                        }
                    }
                } header: {
                    Text("Add a shortcut")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } footer: {
                    if settings.isFull { Text("Your row is full. Remove one to add another.").foregroundStyle(OpenSimmerColor.onSurfaceVariant) }
                }
            }
            Section {
                Toggle(isOn: Binding(
                    get: { settings.autoUpdate },
                    set: { _ in onEvent(RecipeListIntent.OnAutoShortcutsToggled.shared) }
                )) {
                    Text("Update shortcuts on their own")
                }
            } footer: {
                Text(settings.autoUpdate
                    ? "Adds a filter after you pick it on 3 different days. Drops unpinned ones after a month unused."
                    : "Off. Your row only changes when you change it.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            Section {
                Button("Reset to defaults", role: .destructive) { onEvent(RecipeListIntent.OnShortcutsReset.shared) }
                    .foregroundStyle(OpenSimmerColor.error)
            }
        }
        .navigationTitle("Shortcuts")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func row(_ shortcut: RecipeShortcut) -> some View {
        let label = FilterText.shared.shortcut(shortcut: shortcut).localized
        return HStack(spacing: 12) {
            Label {
                VStack(alignment: .leading, spacing: 2) {
                    Text(label)
                    Text(FilterText.shared.shortcutKind(shortcut: shortcut).localized)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(shortcut.pinned ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                }
            } icon: {
                Image(systemName: shortcutSystemImage(shortcut.key))
            }
            Spacer()
            Button {
                onEvent(RecipeListIntent.OnShortcutPinToggled(key: shortcut.key, fromMenu: false))
            } label: {
                Image(systemName: shortcut.pinned ? "pin.fill" : "pin")
                    .foregroundStyle(shortcut.pinned ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
            }
            .buttonStyle(.borderless)
            .accessibilityLabel(shortcut.pinned ? "Unpin \(label)" : "Pin \(label)")
            Button {
                onEvent(RecipeListIntent.OnShortcutRemoved(key: shortcut.key, fromMenu: false))
            } label: {
                Image(systemName: "xmark").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .buttonStyle(.borderless)
            .accessibilityLabel("Remove \(label)")
        }
    }
}

/// No recipes match (NoMatches in FilterSheetsHost.kt): up to four filters to give up, each with
/// what it brings back, and Clear all.
struct NoMatchesView: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 40))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Text("No recipes match").font(OpenSimmerFont.titleLarge)
            Text("Every filter narrows the list. Loosen one of these to see recipes again.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
            if !state.suggestions.isEmpty {
                VStack(spacing: 0) {
                    ForEach(Array(state.suggestions.enumerated()), id: \.offset) { index, suggestion in
                        if index > 0 { Divider().overlay(OpenSimmerColor.outlineVariant) }
                        Button {
                            onEvent(RecipeListIntent.OnFiltersChanged(filters: suggestion.filters, fromSheet: false))
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: atomSystemImage(suggestion.atom))
                                    .frame(width: 20)
                                Text(state.loosenLabel(atom: suggestion.atom).localized)
                                    .font(OpenSimmerFont.bodyLarge)
                                    .foregroundStyle(OpenSimmerColor.onSurface)
                                    .multilineTextAlignment(.leading)
                                Spacer()
                                Text(suggestion.count == 1 ? String(localized: "1 recipe") : String(localized: "\(suggestion.count) recipes"))
                                    .font(OpenSimmerFont.labelLarge)
                                    .foregroundStyle(suggestion.count > 0 ? OpenSimmerColor.tertiary : OpenSimmerColor.onSurfaceVariant)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 14)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
                .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant))
                .frame(maxWidth: 480)
            }
            Button("Clear all filters") { onEvent(RecipeListIntent.OnClearFilters.shared) }
                .outlinedButton()
        }
        .padding(.horizontal, 24)
        .padding(.vertical, 32)
        .frame(maxWidth: .infinity)
    }

    private func atomSystemImage(_ atom: FilterAtom) -> String {
        switch atom.sealedType() {
        case .favorites: "heart"
        case .time: "timer"
        case .rating: "star"
        case .made: "fork.knife"
        case .organizer(let box): box.value.group.systemImage
        case .matchAll: "arrow.triangle.merge"
        case .addedBy: "person"
        }
    }
}
