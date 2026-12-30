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
    /// Set when this screen deletes it: the cookbook leaves the state before Deleted arrives, and
    /// that mustn't read as it going away elsewhere (which would lose the Undo).
    private(set) var isDeleting = false

    /// Gone without this screen deleting it: on another device, or by someone else.
    var isGoneElsewhere: Bool { state.loaded && state.cookbook == nil && !isDeleting }

    init(cookbookId: String) {
        vm = OpenSimmerViewModels.shared.cookbook(cookbookId: cookbookId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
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

    func delete() {
        isDeleting = true
        send(CookbookIntent.OnDelete.shared)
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
                .modifier(CookbookDialogs(model: model, listState: list.state))
                .sheet(isPresented: $model.isChangingFilters) {
                    CookbookFiltersSheet(cookbook: cookbook, model: model)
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
        .onChange(of: model.isGoneElsewhere) { _, gone in
            if gone { onClose() }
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
                CookbookHeader(cookbook: cookbook, summary: listState.cookbookSummary(cookbook: cookbook).localized)
                NarrowChips(state: listState, onEvent: onListEvent, onOpenFilters: onOpenFilters)
                HStack {
                    Text(cookbookCountText(cookbook: cookbook, state: listState))
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Spacer()
                    if narrowed {
                        Button("Clear") { onListEvent(RecipeListIntent.OnClearFilters.shared) }
                            .font(OpenSimmerFont.labelLarge)
                            .foregroundStyle(OpenSimmerColor.primary)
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
                            madeLabel: sortByMade ? recipe.madeLabel().localized : nil,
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
        .background(OpenSimmerColor.surface.ignoresSafeArea())
        .refreshable { await onRefresh() }
        .navigationTitle(cookbook.name)
        .navigationBarTitleDisplayMode(.large)
    }

}

/// "12 recipes", "3 of 12 recipes" while narrowed, or (changing its filters) what it would hold.
func cookbookCountText(cookbook: Cookbook, state: RecipeListState, editing: Bool = false) -> String {
    let narrowed = !state.filters.isEmpty
    if editing {
        return CookbookText.shared.filterComparison(
            count: narrowed ? state.resultCount : state.libraryCount,
            name: cookbook.name,
            now: cookbook.total
        ).localized
    }
    let base = state.libraryCount ?? cookbook.total
    let all = CookbookText.shared.recipeCount(count: base).localized
    if !narrowed { return all }
    guard let result = state.resultCount else { return String(localized: "Counting…") }
    guard base != nil else { return CookbookText.shared.recipeCount(count: result).localized }
    return String(localized: "\(Int(result)) of \(all)")
}

/// Edit details and the delete confirmation, for the phone's cookbook screen and the iPad library.
struct CookbookDialogs: ViewModifier {
    let model: CookbookModel?
    let listState: RecipeListState

    func body(content: Content) -> some View {
        let cookbook = model?.state.cookbook
        content
            .sheet(isPresented: Binding(get: { model?.isEditing ?? false }, set: { model?.isEditing = $0 })) {
                if let model, let cookbook {
                    CookbookEditSheet(
                        cookbook: cookbook,
                        listState: listState,
                        isSaving: model.state.isSaving,
                        onSave: { name, description, isPublic in
                            model.send(CookbookIntent.OnSaveDetails(name: name, description: description, public: isPublic))
                        },
                        onChangeFilters: { model.isChangingFilters = true },
                        onEditInMealie: { model.send(CookbookIntent.OnEditInMealie.shared) }
                    )
                }
            }
            .alert(
                "Delete “\(cookbook?.name ?? "")”?",
                isPresented: Binding(get: { model?.isConfirmingDelete ?? false }, set: { model?.isConfirmingDelete = $0 })
            ) {
                Button("Delete", role: .destructive) { model?.delete() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Your recipes stay where they are. Only this cookbook goes away, for everyone in your household.")
            }
    }
}

struct CookbookHeader: View {
    let cookbook: Cookbook
    let summary: String
    var editing = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if editing {
                Label("Editing filters", systemImage: "pencil")
                    .font(OpenSimmerFont.labelMedium)
                    .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(OpenSimmerColor.primaryContainer, in: RoundedRectangle(cornerRadius: 8))
            }
            if !cookbook.isMine {
                Label("From \(cookbook.householdName)", systemImage: "house")
                    .font(OpenSimmerFont.labelMedium)
                    .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
            }
            if !cookbook.descriptionText.isEmpty {
                Text(cookbook.descriptionText)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            Label {
                Text(summary)
            } icon: {
                Image(systemName: "line.3.horizontal.decrease")
            }
            .font(OpenSimmerFont.bodySmall)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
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
                        label: FilterText.shared.sortChip(sort: state.query.sort).localized,
                        systemImage: "arrow.up.arrow.down",
                        dropdown: true,
                        toggles: false
                    )
                }
                Divider().overlay(OpenSimmerColor.outlineVariant).frame(height: 24)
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
        .font(OpenSimmerFont.bodyMedium)
        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
    }
}

struct EmptyCookbook: View {
    let base: Int
    let narrowed: Bool
    let canChangeFilters: Bool
    let onChangeFilters: () -> Void
    let onClear: () -> Void

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: "book.closed")
                .font(.system(size: 28))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 64, height: 64)
                .background(OpenSimmerColor.surfaceContainerHigh, in: Circle())
            Text(base > 0 ? "None of these match" : "Nothing here yet")
                .font(OpenSimmerFont.headlineSmall)
                .accessibilityAddTraits(.isHeader)
            Text(base > 0
                ? "This cookbook has \(CookbookText.shared.recipeCount(count: Int32(base)).localized), but none fit the chips you picked."
                : "No recipes match this cookbook right now. Ones that do will show up here on their own.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
            if canChangeFilters {
                Button("Change filters", systemImage: "slider.horizontal.3", action: onChangeFilters)
                    .tonalButton()
            }
            if narrowed {
                Button("Clear", action: onClear).tonalButton()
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
                    Text(CookbookText.shared.otherHouseholdNote(cookbook: cookbook).localized)
                }
            } header: {
                Text("\(cookbook.name) · \(CookbookText.shared.menuMeta(cookbook: cookbook).localized)")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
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
struct CookbookEditSheet: View {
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
            ThemedForm {
                Section {
                    TextField("Name", text: $name)
                    TextField("Description (optional)", text: $description, prompt: Text("What’s in it, in a line"))
                }
                Section {
                    Text(listState.cookbookSummary(cookbook: cookbook).localized)
                    if let count = listState.libraryCount ?? cookbook.total {
                        Text("\(CookbookText.shared.recipeCount(count: count).localized) today. New ones that match join on their own.")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    if cookbook.isAdvanced {
                        Label(
                            "Built in Mealie with an “or” between different kinds of filter. OpenSimmer can show it but can’t change it yet.",
                            systemImage: "info.circle"
                        )
                        .font(OpenSimmerFont.bodySmall)
                        Button("Edit filters in Mealie", systemImage: "arrow.up.forward.square", action: onEditInMealie)
                    } else {
                        Button("Change filters", systemImage: "slider.horizontal.3") {
                            dismiss()
                            onChangeFilters()
                        }
                    }
                } header: {
                    Text("Shows")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Section {
                    Toggle(isOn: $isPublic) {
                        Label("Public link", systemImage: "globe")
                    }
                } footer: {
                    Text("Anyone with the link can browse it without signing in, if your group allows public pages.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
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
                    Text(CookbookText.shared.filterComparison(count: list.state.resultCount, name: cookbook.name, now: cookbook.total).localized)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Button {
                        model.send(CookbookIntent.OnSaveFilters(filters: filters))
                    } label: {
                        Text("Save").font(OpenSimmerFont.labelLarge).frame(maxWidth: .infinity, minHeight: 36)
                    }
                    .glassFilledButton()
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
