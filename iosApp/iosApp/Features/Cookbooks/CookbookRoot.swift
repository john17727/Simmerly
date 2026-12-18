import Shared
import SwiftUI

/// Bridges `CookbookViewModel`: one cookbook's details, its menu's actions, and their messages
/// (CollectCookbookEffects in CookbookScreen.kt).
@MainActor
@Observable
final class CookbookModel {
    let vm: CookbookViewModel
    private(set) var state: CookbookState
    var snackbar: SnackbarMessage?
    var isEditing = false
    var isConfirmingDelete = false
    var isChangingFilters = false
    /// Things the screen does for the model: go back after a delete, open another cookbook or a link.
    var deleted: (id: String, name: String)?
    var openCookbookRequest: String?
    var urlToOpen: URL?

    init(cookbookId: String) {
        vm = SimmerlyViewModels.shared.cookbook(cookbookId: cookbookId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] in self?.state = $0 },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] in self?.handle($0) }
        )
    }

    func send(_ intent: CookbookIntent) {
        vm.onEvent(event: intent)
    }

    private func handle(_ effect: CookbookSideEffect) {
        switch effect.sealedType() {
        case .detailsSaved:
            snackbar = SnackbarMessage(text: String(localized: "Saved."))
        case .filtersSaved:
            isChangingFilters = false
            snackbar = SnackbarMessage(text: String(localized: "Filters saved."))
        case .saveFailed:
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t save. Check your connection and try again."))
        case .deleted(let box):
            deleted = (box.value.id, box.value.name)
        case .copied(let box):
            let copy = box.value
            snackbar = SnackbarMessage(
                text: String(localized: "“\(copy.name)” copied to your cookbooks. Your copy is yours to change."),
                actionLabel: String(localized: "Open"),
                action: { [weak self] in self?.openCookbookRequest = copy.id }
            )
        case .copyFailed:
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t copy the cookbook. Check your connection and try again."))
        case .openUrl(let box):
            urlToOpen = URL(string: box.value.url)
        case .copyLink(let box):
            UIPasteboard.general.string = box.value.url
            snackbar = SnackbarMessage(text: String(localized: "Link copied."))
        case .mealieUnreachable:
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t reach your server. Try again when you’re back online."))
        }
    }
}

/// One cookbook (CookbookScreen.kt): its header, chips that narrow it for this user only, and its
/// recipes. The list is a cookbook-scoped recipe list, so sort and filters work as on Recipes.
struct CookbookRoot: View {
    let onRecipeTapped: (String) -> Void
    /// Leave this screen; called when the cookbook is gone (deleted here or elsewhere).
    let onClose: () -> Void
    let onDeleted: (_ id: String, _ name: String) -> Void
    let onReorder: () -> Void
    let onOpenCookbook: (String) -> Void

    @State private var model: CookbookModel
    @State private var list: RecipeListModel
    @Environment(\.openURL) private var openURL

    init(
        cookbookId: String,
        onRecipeTapped: @escaping (String) -> Void,
        onClose: @escaping () -> Void,
        onDeleted: @escaping (_ id: String, _ name: String) -> Void,
        onReorder: @escaping () -> Void,
        onOpenCookbook: @escaping (String) -> Void
    ) {
        self.onRecipeTapped = onRecipeTapped
        self.onClose = onClose
        self.onDeleted = onDeleted
        self.onReorder = onReorder
        self.onOpenCookbook = onOpenCookbook
        _model = State(initialValue: CookbookModel(cookbookId: cookbookId))
        _list = State(initialValue: RecipeListModel(cookbookId: cookbookId))
    }

    var body: some View {
        Group {
            if let cookbook = model.state.cookbook {
                CookbookView(
                    cookbook: cookbook,
                    listState: list.state,
                    recipes: list.recipes,
                    status: list.status,
                    onListEvent: list.send,
                    onOpenFilters: { list.sheet = .filters },
                    onChangeFilters: { model.isChangingFilters = true },
                    onRecipeTapped: { onRecipeTapped($0.id) },
                    onRecipeAppeared: list.loadAround,
                    onRefresh: { await list.refresh() }
                )
                .toolbar {
                    ToolbarItem(placement: .primaryAction) {
                        CookbookMenu(
                            cookbook: cookbook,
                            offline: list.state.offline,
                            onEdit: { model.isEditing = true },
                            onChangeFilters: {
                                if cookbook.isAdvanced { model.send(CookbookIntent.OnEditInMealie.shared) }
                                else { model.isChangingFilters = true }
                            },
                            onReorder: onReorder,
                            onCopyLink: { model.send(CookbookIntent.OnCopyPublicLink.shared) },
                            onCopy: { model.send(CookbookIntent.OnCopy.shared) },
                            onDelete: { model.isConfirmingDelete = true }
                        )
                    }
                }
                .sheet(isPresented: $model.isEditing) {
                    CookbookEditSheet(
                        cookbook: cookbook,
                        listState: list.state,
                        isSaving: model.state.isSaving,
                        onSave: { name, description, isPublic in
                            model.send(CookbookIntent.OnSaveDetails(name: name, description: description, public: isPublic))
                        },
                        onChangeFilters: { model.isChangingFilters = true },
                        onEditInMealie: { model.send(CookbookIntent.OnEditInMealie.shared) }
                    )
                }
                .sheet(isPresented: $model.isChangingFilters) {
                    CookbookFiltersSheet(cookbook: cookbook, model: model)
                }
                .alert(
                    "Delete “\(cookbook.name)”?",
                    isPresented: $model.isConfirmingDelete
                ) {
                    Button("Delete", role: .destructive) { model.send(CookbookIntent.OnDelete.shared) }
                    Button("Cancel", role: .cancel) {}
                } message: {
                    Text("Your recipes stay where they are. Only this cookbook goes away, for everyone in your household.")
                }
            } else {
                ProgressView().opacity(model.state.loaded ? 0 : 1)
            }
        }
        .snackbar($model.snackbar)
        .snackbar($list.snackbar)
        .sheet(item: $list.sheet) { route in
            FilterSheetHost(route: route, state: list.state, onEvent: list.send, onIngredientsOffline: list.ingredientsOffline)
        }
        .task { await model.activate() }
        .task { await list.activate() }
        // Deleted here or on another device: nothing left to show.
        .onChange(of: model.state.loaded && model.state.cookbook == nil) { _, gone in
            if gone && model.deleted == nil { onClose() }
        }
        .onChange(of: model.deleted?.id) { _, id in
            guard let id, let name = model.deleted?.name else { return }
            onDeleted(id, name)
        }
        .onChange(of: model.openCookbookRequest) { _, id in
            guard let id else { return }
            model.openCookbookRequest = nil
            onOpenCookbook(id)
        }
        .onChange(of: model.urlToOpen) { _, url in
            guard let url else { return }
            model.urlToOpen = nil
            openURL(url)
        }
    }
}

/// The cookbook's content: header, narrowing chips, count, and its recipes.
struct CookbookView: View {
    let cookbook: Cookbook
    let listState: RecipeListState
    let recipes: [RecipeSummary]
    let status: PageStatus
    let onListEvent: (RecipeListIntent) -> Void
    let onOpenFilters: () -> Void
    let onChangeFilters: () -> Void
    let onRecipeTapped: (RecipeSummary) -> Void
    let onRecipeAppeared: (Int) -> Void
    let onRefresh: () async -> Void

    private let columns = [GridItem(.adaptive(minimum: 320), spacing: 8, alignment: .top)]

    var body: some View {
        let narrowed = !listState.filters.isEmpty
        // Everything the cookbook holds: counted for this cookbook alone, or its cover's count.
        let base = (listState.libraryCount ?? cookbook.total).map { Int($0) }
        let result = listState.resultCount.map { Int($0) }
        let empty = recipes.isEmpty && !status.isRefreshing && (narrowed ? result == 0 : base == 0)
        let sortByMade = listState.query.sort.key == .LastMade
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if listState.offline {
                    OfflineNote(text: "You’re offline. These are the recipes from the last time you opened this cookbook.")
                        .padding(.bottom, 12)
                }
                CookbookHeader(cookbook: cookbook, summary: listState.cookbookSummary(cookbook: cookbook))
                NarrowChips(state: listState, onEvent: onListEvent, onOpenFilters: onOpenFilters)
                HStack {
                    Text(countText(narrowed: narrowed, base: base, result: result))
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    Spacer()
                    if narrowed {
                        Button("Clear") { onListEvent(RecipeListIntent.OnClearFilters.shared) }
                            .font(SimmerlyFont.labelLarge)
                            .foregroundStyle(SimmerlyColor.primary)
                    }
                }
                .frame(minHeight: 40)
            }
            .padding(.horizontal, 16)

            LazyVGrid(columns: columns, spacing: 8) {
                if empty {
                    EmptyCookbook(
                        base: base ?? 0,
                        narrowed: narrowed,
                        canChangeFilters: (base ?? 0) == 0 && cookbook.isMine && !cookbook.isAdvanced && !listState.offline,
                        onChangeFilters: onChangeFilters,
                        onClear: { onListEvent(RecipeListIntent.OnClearFilters.shared) }
                    )
                    .gridCellColumns(columns.count)
                } else if recipes.isEmpty && status.isRefreshing {
                    ForEach(0..<4, id: \.self) { _ in RecipeCardSkeleton() }
                } else {
                    ForEach(Array(recipes.enumerated()), id: \.element.id) { index, recipe in
                        RecipeCard(
                            recipe: recipe,
                            madeLabel: sortByMade ? recipe.madeLabel() : nil,
                            onFavoriteToggled: { onListEvent(RecipeListIntent.OnFavoriteToggled(recipeId: recipe.id, favorite: $0)) },
                            onTap: { onRecipeTapped(recipe) }
                        )
                        .onAppear { onRecipeAppeared(index) }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 24)

            if status.isAppending && !recipes.isEmpty {
                RecipeCardSkeleton().padding(.horizontal, 16).padding(.bottom, 16)
            }
        }
        .refreshable { await onRefresh() }
        .navigationTitle(cookbook.name)
        .navigationBarTitleDisplayMode(.large)
    }

    private func countText(narrowed: Bool, base: Int?, result: Int?) -> String {
        let all = CookbookText.shared.recipeCount(count: base.map { Int32($0) })
        if !narrowed { return all }
        guard let result else { return String(localized: "Counting…") }
        guard base != nil else { return CookbookText.shared.recipeCount(count: Int32(result)) }
        return String(localized: "\(result) of \(all)")
    }
}

private struct CookbookHeader: View {
    let cookbook: Cookbook
    let summary: String

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if !cookbook.isMine {
                Label("From \(cookbook.householdName)", systemImage: "house")
                    .font(SimmerlyFont.labelMedium)
                    .foregroundStyle(SimmerlyColor.onTertiaryContainer)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(SimmerlyColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
            }
            if !cookbook.descriptionText.isEmpty {
                Text(cookbook.descriptionText)
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            Label {
                Text(summary)
            } icon: {
                Image(systemName: "line.3.horizontal.decrease")
            }
            .font(SimmerlyFont.bodySmall)
            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.bottom, 12)
    }
}

/// Sort, then chips that narrow the cookbook for this user only; Mealie ANDs them with its filter.
private struct NarrowChips: View {
    let state: RecipeListState
    let onEvent: (RecipeListIntent) -> Void
    let onOpenFilters: () -> Void

    var body: some View {
        let filters = state.filters
        let quick = filters.readyIn == .Within30
        // Filters beyond the two chips, so the Filters chip shows when it holds something.
        let others = Int(filters.activeCount) - (filters.favoritesOnly ? 1 : 0) - (quick ? 1 : 0)
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                SortMenu(state: state, onEvent: onEvent) {
                    RailChip(
                        label: FilterText.shared.sortChip(sort: state.query.sort),
                        systemImage: "arrow.up.arrow.down",
                        dropdown: true,
                        toggles: false
                    )
                }
                Divider().frame(height: 24)
                Button {
                    onEvent(RecipeListIntent.OnFiltersChanged(filters: filters.withFavoritesOnly(on: !filters.favoritesOnly), fromSheet: false))
                } label: {
                    RailChip(label: String(localized: "Favorites"), systemImage: filters.favoritesOnly ? "checkmark" : "heart", selected: filters.favoritesOnly)
                }
                Button {
                    onEvent(RecipeListIntent.OnFiltersChanged(filters: filters.withReadyIn(value: quick ? .Any : .Within30), fromSheet: false))
                } label: {
                    RailChip(label: String(localized: "30 min or less"), systemImage: quick ? "checkmark" : "timer", selected: quick)
                }
                Button(action: onOpenFilters) {
                    RailChip(
                        label: others > 0 ? String(localized: "Filters · \(others)") : String(localized: "Filters"),
                        systemImage: "line.3.horizontal.decrease",
                        selected: others > 0,
                        toggles: false
                    )
                }
            }
            .buttonStyle(.plain)
            .padding(.vertical, 4)
        }
        .scrollClipDisabled()
    }
}

struct OfflineNote: View {
    let text: LocalizedStringKey

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "icloud.slash")
            Text(text).frame(maxWidth: .infinity, alignment: .leading)
        }
        .font(SimmerlyFont.bodyMedium)
        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(SimmerlyColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
    }
}

private struct EmptyCookbook: View {
    let base: Int
    let narrowed: Bool
    let canChangeFilters: Bool
    let onChangeFilters: () -> Void
    let onClear: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: "book.closed")
                .font(.system(size: 28))
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .frame(width: 64, height: 64)
                .background(SimmerlyColor.surfaceContainerHigh, in: Circle())
            Text(base > 0 ? "None of these match" : "Nothing here yet")
                .font(SimmerlyFont.headlineSmall)
                .accessibilityAddTraits(.isHeader)
            Text(base > 0
                ? "This cookbook has \(CookbookText.shared.recipeCount(count: Int32(base))), but none fit the chips you picked."
                : "No recipes match this cookbook right now. Ones that do will show up here on their own.")
                .font(SimmerlyFont.bodyMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
            if canChangeFilters {
                Button("Change filters", systemImage: "slider.horizontal.3", action: onChangeFilters)
                    .buttonStyle(.bordered)
            }
            if narrowed {
                Button("Clear", action: onClear).buttonStyle(.bordered)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 32)
    }
}

/// The ⋯ menu. Other households' cookbooks can only be copied or shared; everything needs the
/// server, so offline it says so.
struct CookbookMenu: View {
    let cookbook: Cookbook
    let offline: Bool
    let onEdit: () -> Void
    let onChangeFilters: () -> Void
    let onReorder: () -> Void
    let onCopyLink: () -> Void
    let onCopy: () -> Void
    let onDelete: () -> Void

    var body: some View {
        Menu {
            Section {
                if !cookbook.isMine {
                    Text(CookbookText.shared.otherHouseholdNote(cookbook: cookbook))
                }
            } header: {
                Text("\(cookbook.name) · \(CookbookText.shared.menuMeta(cookbook: cookbook))")
            }
            if cookbook.isMine {
                Section {
                    action("Edit name and details", "pencil", onEdit)
                    action("Change filters", "slider.horizontal.3", onChangeFilters, sub: cookbook.isAdvanced ? String(localized: "Set up in Mealie") : nil)
                    action("Reorder cookbooks", "arrow.up.arrow.down", onReorder)
                    if cookbook.public { action("Copy public link", "link", onCopyLink) }
                }
                Section {
                    action("Delete cookbook", "trash", onDelete, role: .destructive)
                }
            } else {
                action("Make a copy for my household", "doc.on.doc", onCopy)
                if cookbook.public { action("Copy public link", "link", onCopyLink) }
            }
        } label: {
            Label("More for \(cookbook.name)", systemImage: "ellipsis")
        }
    }

    private func action(
        _ title: LocalizedStringKey,
        _ systemImage: String,
        _ perform: @escaping () -> Void,
        sub: String? = nil,
        role: ButtonRole? = nil
    ) -> some View {
        Button(role: role, action: perform) {
            Label {
                Text(title)
                if let note = offline ? String(localized: "Needs your server") : sub { Text(note) }
            } icon: {
                Image(systemName: systemImage)
            }
        }
        .disabled(offline)
    }
}

/// Edit cookbook: name, description, what it shows (with Change filters, or Mealie for one built
/// there), and the public link.
private struct CookbookEditSheet: View {
    let cookbook: Cookbook
    let listState: RecipeListState
    let isSaving: Bool
    let onSave: (String, String, Bool) -> Void
    let onChangeFilters: () -> Void
    let onEditInMealie: () -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var description = ""
    @State private var isPublic = false
    @State private var seeded = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Name", text: $name)
                    TextField("Description (optional)", text: $description, prompt: Text("What’s in it, in a line"))
                }
                Section {
                    Text(listState.cookbookSummary(cookbook: cookbook))
                    if let count = listState.libraryCount ?? cookbook.total {
                        Text("\(CookbookText.shared.recipeCount(count: count)) today. New ones that match join on their own.")
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    }
                    if cookbook.isAdvanced {
                        Label(
                            "Built in Mealie with an “or” between different kinds of filter. Simmerly can show it but can’t change it yet.",
                            systemImage: "info.circle"
                        )
                        .font(SimmerlyFont.bodySmall)
                        Button("Edit filters in Mealie", systemImage: "arrow.up.forward.square", action: onEditInMealie)
                    } else {
                        Button("Change filters", systemImage: "slider.horizontal.3") {
                            dismiss()
                            onChangeFilters()
                        }
                    }
                } header: {
                    Text("Shows")
                }
                Section {
                    Toggle(isOn: $isPublic) {
                        Label("Public link", systemImage: "globe")
                    }
                } footer: {
                    Text("Anyone with the link can browse it without signing in, if your group allows public pages.")
                }
            }
            .navigationTitle("Edit cookbook")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        onSave(name, description, isPublic)
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || isSaving)
                }
            }
        }
        .onAppear {
            guard !seeded else { return }
            seeded = true
            name = cookbook.name
            description = cookbook.descriptionText
            isPublic = cookbook.public
        }
    }
}

/// Change filters (CookbookFiltersScreen.kt): the Filters sheet's body on the cookbook's own
/// filters, counting as they change. Save sends them to the server, which refills the cookbook.
private struct CookbookFiltersSheet: View {
    let cookbook: Cookbook
    let model: CookbookModel
    @Environment(\.dismiss) private var dismiss
    /// Not scoped to the cookbook: the count is what the new filters would hold on their own.
    @State private var list = RecipeListModel(cookbookId: nil, showsRecipes: false)
    @State private var started = false
    @State private var path: [OrganizerGroup] = []

    var body: some View {
        let filters = list.state.filters
        NavigationStack(path: $path) {
            Group {
                if started {
                    FiltersBody(
                        state: list.state,
                        onEvent: list.send,
                        onOpenPicker: { group in
                            if group == .Foods && list.state.offline { list.ingredientsOffline() } else { path.append(group) }
                        },
                        onOpenShortcuts: {},
                        showsShortcuts: false,
                        recordUse: false
                    )
                } else {
                    ProgressView()
                }
            }
            .navigationTitle("Change filters")
            .navigationBarTitleDisplayMode(.inline)
            .navigationDestination(for: OrganizerGroup.self) { group in
                OrganizerPicker(group: group, state: list.state, onEvent: list.send, recordUse: false)
            }
            .safeAreaInset(edge: .bottom) {
                VStack(spacing: 8) {
                    Text(CookbookText.shared.filterComparison(count: list.state.resultCount, name: cookbook.name, now: cookbook.total))
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    Button {
                        model.send(CookbookIntent.OnSaveFilters(filters: filters))
                    } label: {
                        Text("Save").font(SimmerlyFont.labelLarge).frame(maxWidth: .infinity, minHeight: 36)
                    }
                    .buttonStyle(.glassProminent)
                    .disabled(!started || filters.isEmpty || filters.sameAs(other: cookbook.filters) || model.state.isSaving)
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 8)
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close without saving", systemImage: "xmark") { dismiss() }
                }
                if !filters.isEmpty {
                    ToolbarItem(placement: .primaryAction) {
                        Button("Clear all") { list.send(RecipeListIntent.OnClearFilters.shared) }
                    }
                }
            }
        }
        .snackbar(Bindable(model).snackbar)
        .snackbar($list.snackbar)
        .task { await list.activate() }
        // Starts from the cookbook's filters, once; after that the edits are the user's.
        .task(id: started) {
            guard !started, let saved = cookbook.filters else { return }
            list.send(RecipeListIntent.OnFiltersChanged(filters: saved, fromSheet: false))
            started = true
        }
        .presentationDetents([.large])
        .interactiveDismissDisabled(!filters.sameAs(other: cookbook.filters))
    }
}
