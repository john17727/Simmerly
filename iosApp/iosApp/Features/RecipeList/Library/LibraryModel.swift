import Shared
import SwiftUI

/// What the sidebar shows over the library list, pushed in order: Filters, then a picker or
/// Shortcuts. A picker or Shortcuts opened from the rail is pushed straight onto the list.
enum LibraryPane: Hashable {
    case filters
    case picker(OrganizerGroup)
    case shortcuts
}

/// The iPad library (RecipeLibraryState.kt with RecipeLibraryScreen.kt's view models): All recipes or a
/// cookbook, the sidebar's panes, and the cookbook whose filters are being changed.
///
/// Every cookbook opened keeps its models for the rest of the tab's life, as on Compose, so chips
/// picked inside it are still there on coming back.
@MainActor
@Observable
final class LibraryModel {
    let all = RecipeListModel()
    /// The open cookbook's id, or nil for All recipes.
    private(set) var selection: String?
    /// The cookbook whose own filters are being changed; the list previews them.
    private(set) var editing: String?
    var panes: [LibraryPane] = []
    var columns: NavigationSplitViewVisibility = .all
    var isSavingCookbook = false
    private var books: [String: CookbookModel] = [:]
    private var lists: [String: RecipeListModel] = [:]
    /// Not scoped to the cookbook: it shows what the new filters would hold on their own.
    private var editList: RecipeListModel?

    /// The open cookbook's model, or nil on All recipes.
    var book: CookbookModel? { selection.flatMap { books[$0] } }
    var cookbook: Cookbook? { book?.state.cookbook }

    /// The recipes beside the library: everything, the open cookbook's, or the edit's preview.
    var list: RecipeListModel {
        if editing != nil, let editList { return editList }
        if let selection, let list = lists[selection] { return list }
        return all
    }

    /// Opens a cookbook, or All recipes for nil. Leaves any filter change behind.
    func select(_ cookbookId: String?) {
        stopEditing()
        panes = []
        if let cookbookId, books[cookbookId] == nil {
            books[cookbookId] = CookbookModel(cookbookId: cookbookId)
            lists[cookbookId] = RecipeListModel(cookbookId: cookbookId)
        }
        selection = cookbookId
    }

    /// Change filters: the sidebar edits the open cookbook's filters and the list previews them.
    /// A cookbook built in Mealie opens there instead.
    func startEditing() {
        guard let id = selection, let book, let cookbook = book.state.cookbook, editing == nil else { return }
        guard let filters = cookbook.filters else {
            book.send(CookbookIntent.OnEditInMealie.shared)
            book.isChangingFilters = false
            return
        }
        let preview = RecipeListModel()
        preview.send(RecipeListIntent.OnFiltersChanged(filters: filters, fromSheet: false))
        editList = preview
        editing = id
        book.isChangingFilters = true
        panes = [.filters]
        columns = .all
    }

    func stopEditing() {
        guard editing != nil else { return }
        editing = nil
        editList = nil
        book?.isChangingFilters = false
        if panes.first == .filters { panes = [] }
    }

    /// Filters from the rail: opens them, or closes them if they're already open.
    func toggleFilters() {
        if editing == nil && panes == [.filters] {
            panes = []
        } else {
            panes = [.filters]
            columns = .all
        }
    }

    /// A picker or Shortcuts from the rail. While editing, Filters stays under it to go back to.
    func open(_ pane: LibraryPane) {
        panes = editing != nil ? [.filters, pane] : [pane]
        columns = .all
    }

    /// New cookbook: back to All recipes with Filters open; Save there makes it.
    func newCookbook() {
        select(nil)
        panes = [.filters]
        columns = .all
    }

    /// Drops a deleted cookbook's models.
    func forget(_ cookbookId: String) {
        if selection == cookbookId { select(nil) }
        books[cookbookId] = nil
        lists[cookbookId] = nil
    }
}
