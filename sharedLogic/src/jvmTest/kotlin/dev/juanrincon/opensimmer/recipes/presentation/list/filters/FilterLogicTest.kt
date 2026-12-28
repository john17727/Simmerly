package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.english
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSort
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys
import dev.juanrincon.opensimmer.recipes.domain.query.atoms
import dev.juanrincon.opensimmer.recipes.domain.query.atomsWithout
import dev.juanrincon.opensimmer.recipes.domain.query.isOn
import dev.juanrincon.opensimmer.recipes.domain.query.toggle
import dev.juanrincon.opensimmer.recipes.domain.query.without
import kotlin.test.Test

class FilterLogicTest {

    private val names = object : FilterNames {
        val all = mapOf("c1" to "Dinner", "c2" to "Lunch", "f1" to "Chicken", "f2" to "Rice", "t1" to "Weeknight", "w1" to "Wok")
        override fun organizer(group: OrganizerGroup, id: String) = all[id].orEmpty()
        override fun member(userId: String) = mapOf("u1" to "Juan", "u2" to "Sam")[userId].orEmpty()
    }

    @Test
    fun atomsListEveryChoiceAndDroppingOneKeepsTheRest() {
        val filters = RecipeFilters(
            favoritesOnly = true,
            foods = OrganizerFilter(setOf("f1", "f2"), matchAll = true),
            addedBy = setOf("u2"),
        )
        assertThat(filters.atoms()).isEqualTo(
            listOf(
                FilterAtom.Favorites,
                FilterAtom.Organizer(OrganizerGroup.Foods, "f1"),
                FilterAtom.Organizer(OrganizerGroup.Foods, "f2"),
                FilterAtom.MatchAll(OrganizerGroup.Foods),
                FilterAtom.AddedBy("u2"),
            )
        )
        // Dropping down to one ingredient also drops "all of these", which no longer means anything.
        assertThat(filters.without(FilterAtom.Organizer(OrganizerGroup.Foods, "f2")).foods)
            .isEqualTo(OrganizerFilter(setOf("f1"), matchAll = false))
        assertThat(filters.without(FilterAtom.MatchAll(OrganizerGroup.Foods)).foods.matchAll).isFalse()
    }

    @Test
    fun onlyFiltersNoShortcutShowsAreLeftForTheChips() {
        val filters = RecipeFilters(
            favoritesOnly = true,
            readyIn = ReadyIn.Within60,
            categories = OrganizerFilter(setOf("c1", "c2")),
            foods = OrganizerFilter(setOf("f1", "f2"), matchAll = true),
        )
        val shortcuts = listOf(
            RecipeShortcut(ShortcutKeys.FAVORITES),
            // Off: its 30 minutes isn't the hour that's set, so the hour still needs a chip.
            RecipeShortcut(ShortcutKeys.QUICK),
            RecipeShortcut(ShortcutKeys.organizer(OrganizerGroup.Categories, "c1"), label = "Dinner"),
        )
        assertThat(filters.atomsWithout(shortcuts)).isEqualTo(
            listOf(
                FilterAtom.Time(ReadyIn.Within60),
                FilterAtom.Organizer(OrganizerGroup.Categories, "c2"),
                FilterAtom.Organizer(OrganizerGroup.Foods, "f1"),
                FilterAtom.Organizer(OrganizerGroup.Foods, "f2"),
            )
        )
        assertThat(FilterText.atom(FilterAtom.AddedBy("u2"), names).english()).isEqualTo("Added by Sam")
        assertThat(FilterText.atom(FilterAtom.Organizer(OrganizerGroup.Tags, "gone"), names).english()).isEqualTo("Tags")
    }

    @Test
    fun builtInShortcutsToggleTheirFilter() {
        val quick = RecipeShortcut(ShortcutKeys.QUICK)
        val on = quick.toggle(RecipeFilters(readyIn = ReadyIn.Within60))
        assertThat(on.readyIn).isEqualTo(ReadyIn.Within30)
        assertThat(quick.isOn(on)).isTrue()
        assertThat(quick.toggle(on).readyIn).isEqualTo(ReadyIn.Any)
        assertThat(RecipeShortcut(ShortcutKeys.NOT_LATELY).toggle(RecipeFilters()).lastMade)
            .isEqualTo(LastMadeFilter.NotInTheLastMonth)
    }

    @Test
    fun organizerShortcutsToggleOneId() {
        val dinner = RecipeShortcut(ShortcutKeys.organizer(OrganizerGroup.Categories, "c1"), label = "Dinner")
        val on = dinner.toggle(RecipeFilters(categories = OrganizerFilter(setOf("c2"))))
        assertThat(on.categories.ids).isEqualTo(setOf("c2", "c1"))
        assertThat(dinner.isOn(on)).isTrue()
        assertThat(FilterText.shortcut(dinner).english()).isEqualTo("Dinner")
    }

    @Test
    fun theSummaryReadsAsOneSentence() {
        val filters = RecipeFilters(
            categories = OrganizerFilter(setOf("c1")),
            readyIn = ReadyIn.Within30,
        )
        assertThat(FilterText.summary(filters, names).english()).isEqualTo("Dinner recipes ready in 30 minutes or less.")
        val more = RecipeFilters(
            favoritesOnly = true,
            foods = OrganizerFilter(setOf("f1", "f2"), matchAll = true),
            minRating = MinRating.Four,
            addedBy = setOf("u1", "u2"),
        )
        assertThat(FilterText.summary(more, names).english())
            .isEqualTo("Favorite recipes with chicken and rice, rated 4 stars or more, added by Juan or Sam.")
    }

    @Test
    fun namesThisDeviceDoesntKnowAreCounted() {
        // A saved cookbook's ingredients: their names only come from picking them here.
        val filters = RecipeFilters(foods = OrganizerFilter(setOf("f1", "unknown")))
        assertThat(FilterText.summary(filters, names).english()).isEqualTo("Recipes with 2 ingredients.")
        val one = RecipeFilters(foods = OrganizerFilter(setOf("unknown")))
        assertThat(FilterText.summary(one, names).english()).isEqualTo("Recipes with 1 ingredient.")
    }

    @Test
    fun railAndSortWording() {
        assertThat(FilterText.sortChip(RecipeSort()).english()).isEqualTo("Newest first")
        assertThat(FilterText.sortChip(RecipeSort(RecipeSortKey.LastMade)).english()).isEqualTo("Longest since made")
        assertThat(FilterText.sortChip(RecipeSort(RecipeSortKey.Random)).english()).isEqualTo("Shuffled")
        assertThat(FilterText.groupChip(OrganizerGroup.Foods, OrganizerFilter(setOf("f2", "f1")), names).english())
            .isEqualTo("Chicken +1")
        assertThat(FilterText.loosen(FilterAtom.MatchAll(OrganizerGroup.Foods), names).english())
            .isEqualTo("Match any ingredient, not all")
    }

    @Test
    fun madeAgoRoundsLikeTheBoard() {
        val now = kotlin.time.Instant.parse("2026-12-18T12:00:00Z")
        fun ago(days: Int) = FilterText.madeAgo(now - kotlin.time.Duration.parse("${days}d"), now).english()
        assertThat(FilterText.madeAgo(null, now).english()).isEqualTo("Never made")
        assertThat(ago(1)).isEqualTo("Made yesterday")
        assertThat(ago(12)).isEqualTo("Made 12 days ago")
        assertThat(ago(40)).isEqualTo("Made 6 weeks ago")
        assertThat(ago(90)).isEqualTo("Made 3 months ago")
    }
}
