package dev.juanrincon.opensimmer.recipes.domain.query

/** The four organizer groups on the Filters sheet, in its order. */
enum class OrganizerGroup { Categories, Foods, Tags, Tools }

operator fun RecipeFilters.get(group: OrganizerGroup): OrganizerFilter = when (group) {
    OrganizerGroup.Categories -> categories
    OrganizerGroup.Foods -> foods
    OrganizerGroup.Tags -> tags
    OrganizerGroup.Tools -> tools
}

fun RecipeFilters.with(group: OrganizerGroup, filter: OrganizerFilter): RecipeFilters = when (group) {
    OrganizerGroup.Categories -> copy(categories = filter)
    OrganizerGroup.Foods -> copy(foods = filter)
    OrganizerGroup.Tags -> copy(tags = filter)
    OrganizerGroup.Tools -> copy(tools = filter)
}

/** Adds [id] to [group], or takes it out if it's there. */
fun RecipeFilters.toggle(group: OrganizerGroup, id: String): RecipeFilters {
    val current = this[group]
    val ids = if (id in current.ids) current.ids - id else current.ids + id
    return with(group, current.copy(ids = ids))
}
