package dev.juanrincon.opensimmer.recipes.domain.query

/**
 * One thing a filter set can give up: a single choice, an organizer, an "Added by" person, or
 * "all of these" in a group. The no-matches state offers to drop one at a time.
 */
sealed interface FilterAtom {
    data object Favorites : FilterAtom
    data class Time(val readyIn: ReadyIn) : FilterAtom
    data class Rating(val rating: MinRating) : FilterAtom
    data class Made(val lastMade: LastMadeFilter) : FilterAtom
    data class Organizer(val group: OrganizerGroup, val id: String) : FilterAtom
    /** "Match any, not all" for a group that has more than one pick. */
    data class MatchAll(val group: OrganizerGroup) : FilterAtom
    data class AddedBy(val userId: String) : FilterAtom
}

/** Every atom that is set, in the Filters sheet's order. */
fun RecipeFilters.atoms(): List<FilterAtom> = buildList {
    if (favoritesOnly) add(FilterAtom.Favorites)
    if (readyIn != ReadyIn.Any) add(FilterAtom.Time(readyIn))
    if (minRating != MinRating.Any) add(FilterAtom.Rating(minRating))
    if (lastMade != LastMadeFilter.Any) add(FilterAtom.Made(lastMade))
    OrganizerGroup.entries.forEach { group ->
        val filter = this@atoms[group]
        filter.ids.forEach { add(FilterAtom.Organizer(group, it)) }
        if (filter.matchAll && filter.ids.size > 1) add(FilterAtom.MatchAll(group))
    }
    addedBy.forEach { add(FilterAtom.AddedBy(it)) }
}

/**
 * The set filters that none of [shortcuts] shows as on, for the removable chips above the list.
 * "All of these" isn't one: it says how a group's picks combine, so it stays in the Filters pane.
 */
fun RecipeFilters.atomsWithout(shortcuts: List<RecipeShortcut>): List<FilterAtom> {
    val rest = shortcuts.filter { it.isOn(this) }.fold(this) { filters, shortcut -> shortcut.toggle(filters) }
    return rest.atoms().filterNot { it is FilterAtom.MatchAll }
}

/** These filters with [atom] given up. */
fun RecipeFilters.without(atom: FilterAtom): RecipeFilters = when (atom) {
    FilterAtom.Favorites -> copy(favoritesOnly = false)
    is FilterAtom.Time -> copy(readyIn = ReadyIn.Any)
    is FilterAtom.Rating -> copy(minRating = MinRating.Any)
    is FilterAtom.Made -> copy(lastMade = LastMadeFilter.Any)
    is FilterAtom.Organizer -> {
        val current = this[atom.group]
        val ids = current.ids - atom.id
        with(atom.group, current.copy(ids = ids, matchAll = current.matchAll && ids.size > 1))
    }
    is FilterAtom.MatchAll -> with(atom.group, this[atom.group].copy(matchAll = false))
    is FilterAtom.AddedBy -> copy(addedBy = addedBy - atom.userId)
}
