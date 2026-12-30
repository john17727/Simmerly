import Shared
import SwiftUI

/// Which filter sheet is open over the list (FilterSheetsHost.kt). The Filters sheet pushes the
/// pickers and Shortcuts inside itself; from the rail they open as sheets of their own.
enum FilterSheetRoute: Identifiable, Hashable {
    case filters
    case picker(OrganizerGroup)
    case shortcuts
    case save

    var id: String {
        switch self {
        case .filters: "filters"
        case .picker(let group): "picker-\(group)"
        case .shortcuts: "shortcuts"
        case .save: "save"
        }
    }
}

/// Screens pushed inside the Filters sheet.
private enum FiltersPage: Hashable {
    case picker(OrganizerGroup)
    case shortcuts
}

/// Shows `route`'s sheet. Changes apply as they're made, so the list behind is always up to date.
/// `recordUse` is false when editing a cookbook's filters, which don't teach the shortcut row.
struct FilterSheetHost: View {
    let route: FilterSheetRoute
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onIngredientsOffline: () -> Void
    var recordUse = true
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        switch route {
        case .filters:
            FiltersSheet(state: state, onEvent: onEvent, onIngredientsOffline: onIngredientsOffline, recordUse: recordUse)
        case .picker(let group):
            NavigationStack {
                OrganizerPicker(group: group, state: state, onEvent: onEvent, recordUse: recordUse)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Close", systemImage: "xmark") { dismiss() }
                        }
                    }
                    .safeAreaInset(edge: .bottom) { ShowRecipesButton(state: state) { dismiss() } }
            }
            .presentationDetents([.large])
        case .shortcuts:
            NavigationStack {
                ShortcutsList(state: state, onEvent: onEvent)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Done", systemImage: "checkmark") { dismiss() }
                        }
                    }
            }
            .presentationDetents([.large])
        case .save:
            SaveCookbookSheet(state: state, onSave: { onEvent(RecipeListIntent.OnSaveAsCookbook(name: $0)) })
        }
    }
}

// MARK: - Filters

private struct FiltersSheet: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onIngredientsOffline: () -> Void
    let recordUse: Bool
    @Environment(\.dismiss) private var dismiss
    @State private var path: [FiltersPage] = []

    var body: some View {
        NavigationStack(path: $path) {
            FiltersBody(
                state: state,
                onEvent: onEvent,
                onOpenPicker: { group in
                    if group == .Foods && state.offline { onIngredientsOffline() } else { path.append(.picker(group)) }
                },
                onOpenShortcuts: { path.append(.shortcuts) },
                recordUse: recordUse
            )
            .navigationTitle("Filters")
            .navigationBarTitleDisplayMode(.inline)
            // On the page, not the stack, so the form leaves room for it and scrolls clear.
            .safeAreaInset(edge: .bottom) { ShowRecipesButton(state: state) { dismiss() } }
            .toolbar {
                if !state.filters.isEmpty {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Clear all") { onEvent(RecipeListIntent.OnClearFilters.shared) }
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { dismiss() }
                }
            }
            .navigationDestination(for: FiltersPage.self) { page in
                switch page {
                case .picker(let group):
                    OrganizerPicker(group: group, state: state, onEvent: onEvent, recordUse: recordUse)
                        .safeAreaInset(edge: .bottom) { ShowRecipesButton(state: state) { dismiss() } }
                case .shortcuts:
                    ShortcutsList(state: state, onEvent: onEvent)
                }
            }
        }
        .presentationDetents([.large])
    }
}

/// "Show 12 recipes", or "No recipes match" in a quieter style.
struct ShowRecipesButton: View {
    let state: RecipeListState
    let action: () -> Void

    var body: some View {
        let count = state.filters.isEmpty ? state.libraryCount : state.resultCount
        let none = count == 0
        Button(action: action) {
            Text(FilterText.shared.showRecipes(count: count).localized)
                .font(OpenSimmerFont.labelLarge)
                .frame(maxWidth: .infinity, minHeight: 36)
        }
        .buttonStyle(.glassProminent)
        .tint(none ? OpenSimmerColor.surfaceContainerHighest : OpenSimmerColor.primary)
        .foregroundStyle(none ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onPrimary)
        .padding(.horizontal, 24)
        .padding(.bottom, 8)
    }
}

/// Everything on the Filters sheet but its bar and button (FiltersBody in SortAndFiltersSheets.kt).
struct FiltersBody: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onOpenPicker: (OrganizerGroup) -> Void
    let onOpenShortcuts: () -> Void
    /// False on Change filters, where the shortcut row has no part.
    var showsShortcuts = true
    var recordUse = true
    /// What picking here changes, above the filters: the iPad library's cookbooks say so.
    var note: String? = nil

    private var filters: RecipeFilters { state.filters }

    private func set(_ filters: RecipeFilters) {
        onEvent(RecipeListIntent.OnFiltersChanged(filters: filters, fromSheet: recordUse))
    }

    var body: some View {
        ThemedForm {
            if let note {
                Section {
                    Text(note)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            Section {
                Toggle(isOn: Binding(get: { filters.favoritesOnly }, set: { set(filters.withFavoritesOnly(on: $0)) })) {
                    Label("Only my favorites", systemImage: "heart.fill")
                }
            }
            choices("Ready in", ReadyIn.allCases, filters.readyIn, { FilterText.shared.readyIn(value: $0).localized }) {
                set(filters.withReadyIn(value: $0))
            }
            choices("Rating", MinRating.allCases, filters.minRating, { FilterText.shared.rating(value: $0).localized }) {
                set(filters.withMinRating(value: $0))
            }
            choices("Last made", LastMadeFilter.allCases, filters.lastMade, { FilterText.shared.lastMade(value: $0).localized }) {
                set(filters.withLastMade(value: $0))
            }
            ForEach(OrganizerGroup.allCases, id: \.self) { group in
                organizerSection(group)
            }
            if state.members.count > 1 {
                Section(themed: "Added by") {
                    FlowLayout(spacing: 8) {
                        ForEach(state.members, id: \.id) { person in
                            let on = filters.addedBy.contains(person.id)
                            Button { set(filters.togglingAddedBy(userId: person.id)) } label: {
                                RailChip(
                                    label: String(person.name.split(separator: " ").first ?? Substring(person.name)),
                                    systemImage: on ? "checkmark" : "person",
                                    selected: on
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
            if showsShortcuts { Section {
                Button(action: onOpenShortcuts) {
                    HStack {
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Shortcuts").foregroundStyle(OpenSimmerColor.onSurface)
                                Text(shortcutsSummary)
                                    .font(OpenSimmerFont.bodyMedium)
                                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            }
                        } icon: {
                            Image(systemName: "bolt")
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            } }
        }
    }

    private var shortcutsSummary: String {
        let names = state.shortcuts.shortcuts.map { FilterText.shared.shortcut(shortcut: $0).localized }
        return names.isEmpty ? String(localized: "None yet") : names.joined(separator: ", ")
    }

    private func choices<T: Hashable>(
        _ title: LocalizedStringKey,
        _ options: [T],
        _ selected: T,
        _ label: @escaping (T) -> String,
        onPick: @escaping (T) -> Void
    ) -> some View {
        Section(themed: title) {
            FlowLayout(spacing: 8) {
                ForEach(options, id: \.self) { option in
                    let on = option == selected
                    Button { onPick(option) } label: {
                        RailChip(label: label(option), systemImage: on ? "checkmark" : nil, selected: on)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            .padding(.vertical, 4)
        }
    }

    @ViewBuilder
    private func organizerSection(_ group: OrganizerGroup) -> some View {
        let filter = filters.filterFor(group: group)
        let disabled = group == .Foods && state.offline
        Section {
            if disabled {
                Text("Needs your server. Reconnect to filter by ingredient.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            FlowLayout(spacing: 8) {
                ForEach(state.pickedIn(group: group), id: \.id) { organizer in
                    Button {
                        onEvent(RecipeListIntent.OnOrganizerToggled(group: group, organizer: organizer, fromSheet: false))
                    } label: {
                        HStack(spacing: 4) {
                            Text(organizer.name).font(OpenSimmerFont.labelLarge)
                            Image(systemName: "xmark").font(.system(size: 10, weight: .bold))
                        }
                        .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
                        .padding(.horizontal, 10)
                        .frame(height: 32)
                        .background(OpenSimmerColor.secondaryContainer, in: RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Remove \(organizer.name)")
                }
                Button { onOpenPicker(group) } label: {
                    RailChip(
                        label: filter.isActive
                            ? String(localized: "Add")
                            : String(localized: "Add \(FilterText.shared.groupOne(group: group).localized)"),
                        systemImage: "plus",
                        enabled: !disabled,
                        toggles: false
                    )
                }
                .buttonStyle(.plain)
            }
            .padding(.vertical, 4)
        } header: {
            HStack {
                Text(FilterText.shared.groupTitle(group: group).localized)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Spacer()
                if filter.ids.count > 1 {
                    Button {
                        onEvent(RecipeListIntent.OnMatchAllChanged(group: group, matchAll: !filter.matchAll))
                    } label: {
                        Label(filter.matchAll ? "Has all of these" : "Has any of these", systemImage: "arrow.left.arrow.right")
                            .labelStyle(.titleAndIcon)
                    }
                    .font(OpenSimmerFont.labelMedium)
                    .textCase(nil)
                }
            }
        }
    }
}

// MARK: - Picker

/// One group's organizers to tick (OrganizerPickerBody). Ingredients are searched on the server;
/// the rest come from this device.
struct OrganizerPicker: View {
    let group: OrganizerGroup
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    var recordUse = true
    @State private var localQuery = ""

    private var isFoods: Bool { group == .Foods }
    private var query: String { isFoods ? state.foodSearch.query : localQuery }

    var body: some View {
        let filter = state.filters.filterFor(group: group)
        let rows = state.pickerRows(group: group, query: localQuery)
        ThemedList {
            Section {
                Picker("Match", selection: Binding(
                    get: { filter.matchAll },
                    set: { onEvent(RecipeListIntent.OnMatchAllChanged(group: group, matchAll: $0)) }
                )) {
                    Text("Any of these").tag(false)
                    Text("All of these").tag(true)
                }
                .pickerStyle(.segmented)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            } footer: {
                if let hint = FilterText.shared.pickerHint(group: group)?.localized { Text(hint).foregroundStyle(OpenSimmerColor.onSurfaceVariant) }
            }
            Section {
                if isFoods && state.foodSearch.isLoading && rows.isEmpty {
                    HStack { Spacer(); ProgressView(); Spacer() }
                }
                ForEach(rows, id: \.id) { organizer in
                    let on = filter.ids.contains(organizer.id)
                    Button {
                        AppHaptics.toggle(!on)
                        onEvent(RecipeListIntent.OnOrganizerToggled(group: group, organizer: organizer, fromSheet: recordUse))
                    } label: {
                        HStack(spacing: 12) {
                            OpenSimmerCheckbox(checked: on)
                            Text(organizer.name).foregroundStyle(OpenSimmerColor.onSurface)
                            Spacer()
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
                if rows.isEmpty && !(isFoods && state.foodSearch.isLoading) {
                    Text(emptyText)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
        }
        .searchable(
            text: Binding(
                get: { query },
                set: { if isFoods { onEvent(RecipeListIntent.OnFoodSearchChanged(query: $0)) } else { localQuery = $0 } }
            ),
            placement: .navigationBarDrawer(displayMode: .always),
            prompt: Text("Search \(FilterText.shared.groupTitle(group: group).localized.lowercased())")
        )
        .navigationTitle(FilterText.shared.groupTitle(group: group).localized)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if filter.isActive {
                ToolbarItem(placement: .primaryAction) {
                    Button("Clear") { onEvent(RecipeListIntent.OnGroupCleared(group: group)) }
                }
            }
        }
        .task(id: group) { if isFoods { onEvent(RecipeListIntent.OnFoodSearchChanged(query: "")) } }
    }

    private var emptyText: String {
        let title = FilterText.shared.groupTitle(group: group).localized.lowercased()
        let trimmed = query.trimmingCharacters(in: .whitespaces)
        if isFoods && state.foodSearch.failed {
            return String(localized: "Couldn’t reach your server. Try again when you’re back online.")
        }
        if !trimmed.isEmpty { return String(localized: "No \(title) match “\(trimmed)”.") }
        return String(localized: "No \(title) yet.")
    }
}

// MARK: - Save as cookbook

struct SaveCookbookSheet: View {
    let state: RecipeListState
    let onSave: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("Name", text: $name)
                        .textInputAutocapitalization(.sentences)
                        .submitLabel(.done)
                        .focused($focused)
                        .onSubmit(save)
                } footer: {
                    Text("It fills itself: new recipes that match show up on their own.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Section {
                    Text(state.summary().localized)
                        .font(OpenSimmerFont.bodyLarge)
                } header: {
                    Text("Shows")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } footer: {
                    Text("\(state.resultCount.map { "\($0)" } ?? "…") recipes today. Everyone in your household sees it under Cookbooks. Sort order isn’t saved.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .navigationTitle("Save as a cookbook")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark", action: save)
                        .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || state.isSavingCookbook)
                }
            }
            .onAppear { focused = true }
        }
        .presentationDetents([.medium, .large])
    }

    private func save() {
        guard !name.trimmingCharacters(in: .whitespaces).isEmpty else { return }
        onSave(name)
        dismiss()
    }
}
