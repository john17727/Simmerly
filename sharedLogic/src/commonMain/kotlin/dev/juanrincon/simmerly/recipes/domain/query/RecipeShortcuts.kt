package dev.juanrincon.simmerly.recipes.domain.query

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * A chip next to Sort that turns one filter on or off. [key] names the filter: one of the
 * [ShortcutKeys] constants, or an organizer key from [ShortcutKeys.organizer]. [label] is kept
 * for organizer shortcuts, whose names come from the server.
 */
@Serializable
data class RecipeShortcut(
    val key: String,
    val label: String? = null,
    val pinned: Boolean = false,
    /** Added for the user and not tapped yet: it wears a ring until then. */
    val isNew: Boolean = false,
)

@Serializable
data class RecipeShortcutSettings(
    val shortcuts: List<RecipeShortcut> = ShortcutKeys.defaults,
    /** "Update shortcuts on their own". Learning arrives later; the switch is kept already. */
    val autoUpdate: Boolean = true,
) {
    val isFull: Boolean get() = shortcuts.size >= ShortcutKeys.MAX
}

object ShortcutKeys {
    const val FAVORITES = "fav"
    const val QUICK = "quick"
    const val NOT_LATELY = "lately"
    const val TOP_RATED = "top"
    const val MAX = 4

    val defaults: List<RecipeShortcut> = listOf(
        RecipeShortcut(FAVORITES),
        RecipeShortcut(QUICK),
        RecipeShortcut(NOT_LATELY),
    )

    fun organizer(group: OrganizerGroup, id: String): String = "${group.name}:$id"

    /** The organizer a key names, or null for the built-in shortcuts. */
    fun parseOrganizer(key: String): Pair<OrganizerGroup, String>? {
        val group = OrganizerGroup.entries.firstOrNull { key.startsWith("${it.name}:") } ?: return null
        return group to key.removePrefix("${group.name}:")
    }
}

fun RecipeShortcut.isOn(filters: RecipeFilters): Boolean = when (key) {
    ShortcutKeys.FAVORITES -> filters.favoritesOnly
    ShortcutKeys.QUICK -> filters.readyIn == ReadyIn.Within30
    ShortcutKeys.NOT_LATELY -> filters.lastMade == LastMadeFilter.NotInTheLastMonth
    ShortcutKeys.TOP_RATED -> filters.minRating == MinRating.Four
    else -> ShortcutKeys.parseOrganizer(key)?.let { [group, id] -> id in filters[group].ids } ?: false
}

fun RecipeShortcut.toggle(filters: RecipeFilters): RecipeFilters {
    val on = isOn(filters)
    return when (key) {
        ShortcutKeys.FAVORITES -> filters.copy(favoritesOnly = !on)
        ShortcutKeys.QUICK -> filters.copy(readyIn = if (on) ReadyIn.Any else ReadyIn.Within30)
        ShortcutKeys.NOT_LATELY ->
            filters.copy(lastMade = if (on) LastMadeFilter.Any else LastMadeFilter.NotInTheLastMonth)
        ShortcutKeys.TOP_RATED -> filters.copy(minRating = if (on) MinRating.Any else MinRating.Four)
        else -> ShortcutKeys.parseOrganizer(key)?.let { [group, id] -> filters.toggle(group, id) } ?: filters
    }
}

/** The shortcut row, kept on this device for each signed-in account. */
interface RecipeShortcutsRepository {
    fun observe(): Flow<RecipeShortcutSettings>

    suspend fun update(transform: (RecipeShortcutSettings) -> RecipeShortcutSettings)
}
