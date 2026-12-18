package dev.juanrincon.simmerly.recipes.presentation.list.filters

import dev.juanrincon.simmerly.recipes.domain.query.FilterAtom
import dev.juanrincon.simmerly.recipes.domain.query.LastMadeFilter
import dev.juanrincon.simmerly.recipes.domain.query.MinRating
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerFilter
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup
import dev.juanrincon.simmerly.recipes.domain.query.ReadyIn
import dev.juanrincon.simmerly.recipes.domain.query.RecipeFilters
import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcut
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSort
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSortKey
import dev.juanrincon.simmerly.recipes.domain.query.ShortcutKeys
import dev.juanrincon.simmerly.recipes.domain.query.get
import kotlin.math.roundToInt
import kotlin.time.Instant

/** Names for ids: organizers by group, and people for "Added by". Unknown ids give "". */
interface FilterNames {
    fun organizer(group: OrganizerGroup, id: String): String
    fun member(userId: String): String
}

/** The words on the rail and the Sort and Filters sheets, shared by every platform. */
object FilterText {

    fun readyIn(value: ReadyIn): String = when (value) {
        ReadyIn.Any -> "Any time"
        ReadyIn.Within15 -> "15 min or less"
        ReadyIn.Within30 -> "30 min or less"
        ReadyIn.Within60 -> "1 hr or less"
        ReadyIn.OverAnHour -> "Over 1 hr"
    }

    fun rating(value: MinRating): String = when (value) {
        MinRating.Any -> "Any"
        MinRating.Three -> "3+ stars"
        MinRating.Four -> "4+ stars"
        MinRating.Five -> "5 stars"
    }

    fun lastMade(value: LastMadeFilter): String = when (value) {
        LastMadeFilter.Any -> "Any time"
        LastMadeFilter.Never -> "Never made"
        LastMadeFilter.NotInTheLastMonth -> "Not in the last month"
    }

    fun groupTitle(group: OrganizerGroup): String = when (group) {
        OrganizerGroup.Categories -> "Categories"
        OrganizerGroup.Foods -> "Ingredients"
        OrganizerGroup.Tags -> "Tags"
        OrganizerGroup.Tools -> "Tools"
    }

    fun groupOne(group: OrganizerGroup): String = when (group) {
        OrganizerGroup.Categories -> "category"
        OrganizerGroup.Foods -> "ingredient"
        OrganizerGroup.Tags -> "tag"
        OrganizerGroup.Tools -> "tool"
    }

    fun pickerHint(group: OrganizerGroup): String? = when (group) {
        OrganizerGroup.Foods -> "Pick what you have on hand. “All of these” finds recipes that use every one."
        OrganizerGroup.Tools -> "Handy when the oven’s busy or you only packed one pan."
        else -> null
    }

    fun sortLabel(key: RecipeSortKey): String = when (key) {
        RecipeSortKey.DateAdded -> "Date added"
        RecipeSortKey.Name -> "Name"
        RecipeSortKey.Rating -> "Rating"
        RecipeSortKey.TotalTime -> "Total time"
        RecipeSortKey.LastMade -> "Last made"
        RecipeSortKey.LastEdited -> "Last edited"
        RecipeSortKey.Random -> "Surprise me"
    }

    /** The two directions, default first; empty for "Surprise me". */
    fun sortDirections(key: RecipeSortKey): List<String> = when (key) {
        RecipeSortKey.DateAdded -> listOf("Newest first", "Oldest first")
        RecipeSortKey.Name -> listOf("A to Z", "Z to A")
        RecipeSortKey.Rating -> listOf("Highest first", "Lowest first")
        RecipeSortKey.TotalTime -> listOf("Quickest first", "Longest first")
        RecipeSortKey.LastMade -> listOf("Longest ago", "Most recent")
        RecipeSortKey.LastEdited -> listOf("Recently edited", "Least recent")
        RecipeSortKey.Random -> emptyList()
    }

    /** The Sort chip on the rail. */
    fun sortChip(sort: RecipeSort): String = when (sort.key) {
        RecipeSortKey.Random -> "Shuffled"
        RecipeSortKey.LastMade -> if (sort.reversed) "Made most recently" else "Longest since made"
        else -> sortDirections(sort.key)[if (sort.reversed) 1 else 0]
    }

    fun shortcut(shortcut: RecipeShortcut): String = when (shortcut.key) {
        ShortcutKeys.FAVORITES -> "Favorites"
        ShortcutKeys.QUICK -> "30 min or less"
        ShortcutKeys.NOT_LATELY -> "Not made lately"
        ShortcutKeys.TOP_RATED -> "4+ stars"
        else -> shortcut.label.orEmpty()
    }

    /** Why a shortcut is in the row, under its name in its menu. */
    fun shortcutWhy(shortcut: RecipeShortcut, autoUpdate: Boolean): String {
        if (shortcut.pinned) return "Pinned, so it stays in your row."
        val origin = if (isStarter(shortcut)) "A starter shortcut." else "Added because you pick it often."
        return if (autoUpdate) "$origin It goes away if you don’t use it for a month." else origin
    }

    /** A shortcut's line in the Shortcuts list. */
    fun shortcutKind(shortcut: RecipeShortcut): String = when {
        shortcut.pinned -> "Pinned"
        isStarter(shortcut) -> "Starter shortcut"
        else -> "Learned from your picks"
    }

    /** One of the shortcuts the row starts with, rather than one learned from use. */
    fun isStarter(shortcut: RecipeShortcut): Boolean = ShortcutKeys.defaults.any { it.key == shortcut.key }

    /** A rail chip for a group: its title, or the first pick and how many more. */
    fun groupChip(group: OrganizerGroup, filter: OrganizerFilter, names: FilterNames): String {
        val picked = filter.ids.map { names.organizer(group, it) }.sorted()
        return when {
            picked.isEmpty() -> groupTitle(group)
            picked.size == 1 -> picked.single()
            else -> "${picked.first()} +${picked.size - 1}"
        }
    }

    /** A "loosen" suggestion when nothing matches. */
    fun loosen(atom: FilterAtom, names: FilterNames): String = when (atom) {
        FilterAtom.Favorites -> "Remove “Favorites”"
        is FilterAtom.Time -> "Remove “${readyIn(atom.readyIn)}”"
        is FilterAtom.Rating -> "Remove “${rating(atom.rating)}”"
        is FilterAtom.Made -> "Remove “${lastMade(atom.lastMade)}”"
        is FilterAtom.Organizer -> "Remove “${names.organizer(atom.group, atom.id)}”"
        is FilterAtom.MatchAll -> "Match any ${groupOne(atom.group)}, not all"
        is FilterAtom.AddedBy -> "Remove “Added by ${names.member(atom.userId)}”"
    }

    fun showRecipes(count: Int?): String = when (count) {
        null -> "Show recipes"
        0 -> "No recipes match"
        1 -> "Show 1 recipe"
        else -> "Show $count recipes"
    }

    /** One sentence describing [filters], for Save as cookbook and a cookbook's header. */
    fun summary(filters: RecipeFilters, names: FilterNames): String {
        fun list(group: OrganizerGroup, lower: Boolean): String {
            val filter = filters[group]
            val words = filter.ids.map { names.organizer(group, it) }.filter { it.isNotBlank() }.sorted()
                .map { if (lower) it.lowercase() else it }
            // Names this device doesn't know (a saved cookbook's ingredients): say how many instead.
            if (words.size < filter.ids.size) {
                val n = filter.ids.size
                return if (n == 1) "1 ${groupOne(group)}" else "$n ${groupTitle(group).lowercase()}"
            }
            return join(words, filter.matchAll)
        }
        var lead = if (filters.categories.isActive) list(OrganizerGroup.Categories, false) + " recipes" else "Recipes"
        if (filters.favoritesOnly) lead = "Favorite " + lead.lowercase()
        val parts = mutableListOf<String>()
        if (filters.foods.isActive) parts += "with " + list(OrganizerGroup.Foods, true)
        if (filters.tags.isActive) parts += "tagged " + list(OrganizerGroup.Tags, false)
        if (filters.tools.isActive) parts += "using " + list(OrganizerGroup.Tools, true)
        when (filters.readyIn) {
            ReadyIn.Any -> Unit
            ReadyIn.OverAnHour -> parts += "that take over an hour"
            ReadyIn.Within60 -> parts += "ready in an hour or less"
            else -> parts += "ready in ${filters.readyIn.maxMinutes} minutes or less"
        }
        when (filters.minRating) {
            MinRating.Any -> Unit
            MinRating.Five -> parts += "rated 5 stars"
            else -> parts += "rated ${filters.minRating.stars} stars or more"
        }
        when (filters.lastMade) {
            LastMadeFilter.Any -> Unit
            LastMadeFilter.Never -> parts += "you haven’t made yet"
            LastMadeFilter.NotInTheLastMonth -> parts += "not made in the last month"
        }
        if (filters.addedBy.isNotEmpty()) {
            parts += "added by " + join(filters.addedBy.map { names.member(it) }.sorted(), all = false)
        }
        // The first detail follows the lead without a comma: "Dinner recipes ready in 30 minutes".
        val rest = parts.joinToString(", ")
        return (if (rest.isEmpty()) lead else "$lead $rest") + "."
    }

    /** A card's "last made" line while sorting by it. */
    fun madeAgo(lastMade: Instant?, now: Instant): String {
        if (lastMade == null) return "Never made"
        val days = (now - lastMade).inWholeDays
        return when {
            days <= 0 -> "Made today"
            days == 1L -> "Made yesterday"
            days < 14 -> "Made $days days ago"
            days < 60 -> "Made ${(days / 7.0).roundToInt()} weeks ago"
            else -> "Made ${(days / 30.0).roundToInt()} months ago"
        }
    }

    private fun join(words: List<String>, all: Boolean): String = when (words.size) {
        0 -> ""
        1 -> words.single()
        else -> words.dropLast(1).joinToString(", ") + (if (all) " and " else " or ") + words.last()
    }
}
