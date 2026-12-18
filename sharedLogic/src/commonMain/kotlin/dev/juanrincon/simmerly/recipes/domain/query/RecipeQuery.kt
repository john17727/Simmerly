package dev.juanrincon.simmerly.recipes.domain.query

/**
 * The sort options on the Sort sheet, in its order. [defaultAscending] is the direction listed
 * first on the sheet ("Newest first", "A to Z", …). [Random] has no direction.
 */
enum class RecipeSortKey(val defaultAscending: Boolean) {
    DateAdded(defaultAscending = false),
    Name(defaultAscending = true),
    Rating(defaultAscending = false),
    TotalTime(defaultAscending = true),
    LastMade(defaultAscending = true),
    LastEdited(defaultAscending = false),
    Random(defaultAscending = false),
}

/**
 * [reversed] flips [key]'s default direction. [seed] keeps a "Surprise me" order stable across
 * pages; a new seed (pull to refresh) gives a new order.
 */
data class RecipeSort(
    val key: RecipeSortKey = RecipeSortKey.DateAdded,
    val reversed: Boolean = false,
    val seed: String? = null,
) {
    val ascending: Boolean get() = if (reversed) !key.defaultAscending else key.defaultAscending
    val isDefault: Boolean get() = key == RecipeSortKey.DateAdded && !reversed
}

/** "Ready in": a cap on total time, or [OverAnHour]. */
enum class ReadyIn(val maxMinutes: Int?) {
    Any(null),
    Within15(15),
    Within30(30),
    Within60(60),
    OverAnHour(null),
}

enum class MinRating(val stars: Int?) {
    Any(null),
    Three(3),
    Four(4),
    Five(5),
}

enum class LastMadeFilter {
    Any,
    Never,
    /** Made more than a month ago, or never. */
    NotInTheLastMonth,
}

/** One organizer group (categories, ingredients, tags or tools): ids, and Any vs All of them. */
data class OrganizerFilter(
    val ids: Set<String> = emptySet(),
    val matchAll: Boolean = false,
) {
    val isActive: Boolean get() = ids.isNotEmpty()
}

/** Every filter on the Filters sheet. The default value filters nothing. */
data class RecipeFilters(
    val favoritesOnly: Boolean = false,
    val readyIn: ReadyIn = ReadyIn.Any,
    val minRating: MinRating = MinRating.Any,
    val lastMade: LastMadeFilter = LastMadeFilter.Any,
    val categories: OrganizerFilter = OrganizerFilter(),
    val foods: OrganizerFilter = OrganizerFilter(),
    val tags: OrganizerFilter = OrganizerFilter(),
    val tools: OrganizerFilter = OrganizerFilter(),
    /** User ids from "Added by". */
    val addedBy: Set<String> = emptySet(),
) {
    /** The number on the Filters button: one per filter that is set, whatever it holds. */
    val activeCount: Int
        get() = listOf(
            favoritesOnly,
            readyIn != ReadyIn.Any,
            minRating != MinRating.Any,
            lastMade != LastMadeFilter.Any,
            categories.isActive,
            foods.isActive,
            tags.isActive,
            tools.isActive,
            addedBy.isNotEmpty(),
        ).count { it }

    val isEmpty: Boolean get() = activeCount == 0

    /** Ingredients are the one filter that can't run on this device: summaries don't hold them. */
    val needsServer: Boolean get() = foods.isActive
}

/**
 * What the recipe list shows: filters, sort, an optional cookbook it is scoped to (its own filter
 * is applied by the server and ANDed with [filters]) and search text.
 */
data class RecipeQuery(
    val filters: RecipeFilters = RecipeFilters(),
    val sort: RecipeSort = RecipeSort(),
    val cookbookId: String? = null,
    val search: String = "",
) {
    /** The plain list: no filter, no cookbook, no search, default sort. */
    val isDefault: Boolean
        get() = filters.isEmpty && sort.isDefault && cookbookId == null && search.isBlank()

    /**
     * A stable identity for caching results. Sets are sorted so the same query always gives the
     * same key, whatever order its ids were picked in.
     */
    fun key(): String = buildString {
        append("s=").append(sort.key.name).append(if (sort.ascending) ":asc" else ":desc")
        sort.seed?.takeIf { sort.key == RecipeSortKey.Random }?.let { append(":").append(it) }
        cookbookId?.let { append("|cb=").append(it) }
        search.trim().takeIf { it.isNotEmpty() }?.let { append("|q=").append(it.lowercase()) }
        with(filters) {
            if (favoritesOnly) append("|fav")
            if (readyIn != ReadyIn.Any) append("|time=").append(readyIn.name)
            if (minRating != MinRating.Any) append("|rating=").append(minRating.name)
            if (lastMade != LastMadeFilter.Any) append("|made=").append(lastMade.name)
            appendGroup("cat", categories)
            appendGroup("food", foods)
            appendGroup("tag", tags)
            appendGroup("tool", tools)
            if (addedBy.isNotEmpty()) append("|by=").append(addedBy.sorted().joinToString(","))
        }
    }

    private fun StringBuilder.appendGroup(name: String, group: OrganizerFilter) {
        if (!group.isActive) return
        append('|').append(name).append(if (group.matchAll) "&=" else "=")
        append(group.ids.sorted().joinToString(","))
    }
}
