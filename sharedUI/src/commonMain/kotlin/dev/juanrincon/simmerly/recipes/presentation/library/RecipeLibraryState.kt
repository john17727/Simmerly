package dev.juanrincon.simmerly.recipes.presentation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.juanrincon.simmerly.cookbooks.domain.Cookbook
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup

/** What the library's side pane shows. Pickers and Shortcuts remember whether to go back to Filters. */
sealed interface LibraryPane {
    data object Library : LibraryPane
    data object Filters : LibraryPane
    data class Picker(val group: OrganizerGroup, val fromFilters: Boolean) : LibraryPane
    data class Shortcuts(val fromFilters: Boolean) : LibraryPane
}

/** The cookbook the desktop detail pane shows while no recipe is open. */
data class LibraryCover(
    val cookbook: Cookbook,
    val summary: String,
    val count: Int?,
    val offline: Boolean,
)

/** Change filters on desktop: the detail pane compares the cookbook now with after saving. */
data class LibraryPreview(
    val name: String,
    val before: String,
    val beforeCount: Int?,
    val after: String,
    val afterCount: Int?,
)

/** What a cover button asks the library to do. */
enum class CoverAction { ChangeFilters, EditDetails, EditInMealie, CopyLink, Copy }

/**
 * The foldable and desktop library's place: All recipes or a cookbook, what the side pane shows,
 * and the cookbook whose filters are being changed. Held above the recipe tab's back stack so the
 * desktop detail pane, which sits outside the library, can show the cookbook's cover.
 */
@Stable
class RecipeLibraryState(
    selection: String? = null,
    pane: LibraryPane = LibraryPane.Library,
    editing: String? = null,
) {
    /** The open cookbook's id, or null for All recipes. */
    var selection: String? by mutableStateOf(selection)
        private set
    var pane: LibraryPane by mutableStateOf(pane)

    /** The cookbook whose own filters are being changed; the list previews them. */
    var editing: String? by mutableStateOf(editing)
        private set

    /** Whether the edit list has been given the cookbook's filters yet, once per edit. */
    var editSeeded: Boolean = editing != null

    /** Published by the library for the desktop detail pane while no recipe is open. */
    var cover: LibraryCover? by mutableStateOf(null)
    var preview: LibraryPreview? by mutableStateOf(null)

    /** Set by the library: what the cover's buttons do. */
    var onCoverAction: (CoverAction) -> Unit = {}

    /** Opens a cookbook, or All recipes for null. Leaves any filter change behind. */
    fun select(cookbookId: String?) {
        selection = cookbookId
        editing = null
        pane = LibraryPane.Library
    }

    /** Change filters: the side pane edits [cookbookId]'s filters and the list previews them. */
    fun startEditing(cookbookId: String) {
        selection = cookbookId
        editing = cookbookId
        editSeeded = false
        pane = LibraryPane.Filters
    }

    fun stopEditing() {
        editing = null
        pane = LibraryPane.Library
    }

    /** Back from wherever the side pane is, one step; false when there's nowhere to go. */
    fun back(): Boolean {
        when (val current = pane) {
            is LibraryPane.Picker -> pane = if (current.fromFilters) LibraryPane.Filters else LibraryPane.Library
            is LibraryPane.Shortcuts -> pane = if (current.fromFilters) LibraryPane.Filters else LibraryPane.Library
            LibraryPane.Filters -> if (editing != null) stopEditing() else pane = LibraryPane.Library
            LibraryPane.Library -> if (selection != null) select(null) else return false
        }
        return true
    }

    companion object {
        val Saver = listSaver<RecipeLibraryState, Any?>(
            save = { state ->
                val pane = state.pane
                listOf(
                    state.selection,
                    state.editing,
                    when (pane) {
                        LibraryPane.Library -> "library"
                        LibraryPane.Filters -> "filters"
                        is LibraryPane.Picker -> "picker"
                        is LibraryPane.Shortcuts -> "shortcuts"
                    },
                    (pane as? LibraryPane.Picker)?.group?.name,
                    when (pane) {
                        is LibraryPane.Picker -> pane.fromFilters
                        is LibraryPane.Shortcuts -> pane.fromFilters
                        else -> false
                    },
                )
            },
            restore = { saved ->
                val fromFilters = saved[4] as Boolean
                val pane = when (saved[2]) {
                    "filters" -> LibraryPane.Filters
                    "picker" -> (saved[3] as String?)
                        ?.let { name -> OrganizerGroup.entries.firstOrNull { it.name == name } }
                        ?.let { LibraryPane.Picker(it, fromFilters) }
                        ?: LibraryPane.Library
                    "shortcuts" -> LibraryPane.Shortcuts(fromFilters)
                    else -> LibraryPane.Library
                }
                RecipeLibraryState(selection = saved[0] as String?, pane = pane, editing = saved[1] as String?)
            },
        )
    }
}

@Composable
fun rememberRecipeLibraryState(): RecipeLibraryState = rememberSaveable(saver = RecipeLibraryState.Saver) {
    RecipeLibraryState()
}
