@file:Suppress("unused") // Used from Swift

package dev.juanrincon.opensimmer

import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookText
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.get
import dev.juanrincon.opensimmer.recipes.domain.query.isOn
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterText
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import kotlin.time.Clock

/*
 * The recipe filters for Swift. Swift export can't read a map keyed by a Kotlin enum, has no
 * default arguments (so no handy `copy`), and can't pass a state as the `FilterNames` interface;
 * these cover each. Being in the root package, they arrive as Swift extensions on their receivers.
 */

/** One group's filter: its picked ids and Any vs All. */
fun RecipeFilters.filterFor(group: OrganizerGroup): OrganizerFilter = this[group]

fun RecipeFilters.withFavoritesOnly(on: Boolean): RecipeFilters = copy(favoritesOnly = on)

fun RecipeFilters.withReadyIn(value: ReadyIn): RecipeFilters = copy(readyIn = value)

fun RecipeFilters.withMinRating(value: MinRating): RecipeFilters = copy(minRating = value)

fun RecipeFilters.withLastMade(value: LastMadeFilter): RecipeFilters = copy(lastMade = value)

/** Adds [userId] to "Added by", or takes them out if they're there. */
fun RecipeFilters.togglingAddedBy(userId: String): RecipeFilters =
    copy(addedBy = if (userId in addedBy) addedBy - userId else addedBy + userId)

/** The categories, tags or tools on this device (ingredients are searched instead). */
fun RecipeListState.organizersIn(group: OrganizerGroup): List<Organizer> = organizers[group].orEmpty()

/** The picked organizers of [group] with their names, A to Z. */
fun RecipeListState.pickedIn(group: OrganizerGroup): List<Organizer> =
    filters[group].ids.map { Organizer(it, organizer(group, it)) }.sortedBy { it.name.lowercase() }

/**
 * The picker's rows: what's picked first (matching [query]), then the rest. Ingredients come from
 * the server search, so for them [query] is the state's food search.
 */
fun RecipeListState.pickerRows(group: OrganizerGroup, query: String): List<Organizer> {
    val isFoods = group == OrganizerGroup.Foods
    val text = (if (isFoods) foodSearch.query else query).trim()
    val picked = filters[group].ids
    val candidates = if (isFoods) foodSearch.results
    else organizersIn(group).filter { text.isEmpty() || it.name.contains(text, ignoreCase = true) }
    val selected = pickedIn(group).filter { text.isEmpty() || it.name.contains(text, ignoreCase = true) }
    return selected + candidates.filterNot { it.id in picked }
}

fun RecipeListState.groupChip(group: OrganizerGroup): UiText = FilterText.groupChip(group, filters[group], this)

fun RecipeListState.summary(): UiText = FilterText.summary(filters, this)

fun RecipeListState.loosenLabel(atom: FilterAtom): UiText = FilterText.loosen(atom, this)

fun RecipeShortcut.isOnIn(filters: RecipeFilters): Boolean = isOn(filters)

/** "Made 3 weeks ago", for a card while the list is sorted by last made. */
fun RecipeSummary.madeLabel(): UiText = FilterText.madeAgo(lastMade, Clock.System.now())

/** What [cookbook] shows, in words, with this state's names for its organizers. */
fun RecipeListState.cookbookSummary(cookbook: Cookbook): UiText = CookbookText.summary(cookbook, this)

/** Kotlin equality, which Swift's `==` on bridged classes doesn't promise. */
fun RecipeFilters.sameAs(other: RecipeFilters?): Boolean = this == other
