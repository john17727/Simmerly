package dev.juanrincon.opensimmer.recipes.data.query

import assertk.assertThat
import assertk.assertions.containsExactly
import dev.juanrincon.opensimmer.core.aRecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSort
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class LocalRecipeFilterTest {

    private val now = Instant.parse("2026-12-18T00:00:00Z")

    private fun recipe(
        id: String,
        minutes: Int? = 30,
        rating: Double? = null,
        madeDaysAgo: Int? = null,
        tags: List<String> = emptyList(),
        categories: List<String> = emptyList(),
        tools: List<String> = emptyList(),
        owner: String = "u1",
        addedDaysAgo: Int = 0,
    ) = FilterableRecipe(
        recipe = aRecipeEntity(id = id, name = "Recipe $id", createdAt = now - addedDaysAgo.days).copy(
            totalTimeSeconds = minutes?.times(60),
            rating = rating,
            lastMade = madeDaysAgo?.let { now - it.days },
            userId = owner,
        ),
        tags = tags.map { TagEntity(it, "g", it, it) },
        categories = categories.map { CategoryEntity(it, "g", it, it) },
        tools = tools.map { ToolEntity(it, "g", it, it) },
    )

    private val library = listOf(
        recipe("quick", minutes = 20, rating = 5.0, madeDaysAgo = 3, tags = listOf("t1"), addedDaysAgo = 1),
        recipe("slow", minutes = 90, rating = 4.0, madeDaysAgo = 40, tags = listOf("t1", "t2"), addedDaysAgo = 2),
        recipe("never", minutes = null, rating = null, categories = listOf("c1"), tools = listOf("w1"), owner = "u2", addedDaysAgo = 3),
    )

    private fun ids(filters: RecipeFilters = RecipeFilters(), sort: RecipeSort = RecipeSort(), favorites: Set<String> = emptySet()) =
        LocalRecipeFilter.apply(library, RecipeQuery(filters, sort), favorites, now).map { it.recipe.id }

    @Test
    fun noFiltersKeepsEverythingNewestFirst() {
        assertThat(ids()).containsExactly("quick", "slow", "never")
    }

    @Test
    fun readyInSkipsRecipesWithoutATime() {
        assertThat(ids(RecipeFilters(readyIn = ReadyIn.Within30))).containsExactly("quick")
        assertThat(ids(RecipeFilters(readyIn = ReadyIn.OverAnHour))).containsExactly("slow")
    }

    @Test
    fun ratingAndFavorites() {
        assertThat(ids(RecipeFilters(minRating = MinRating.Five))).containsExactly("quick")
        assertThat(ids(RecipeFilters(favoritesOnly = true), favorites = setOf("slow"))).containsExactly("slow")
    }

    @Test
    fun lastMade() {
        assertThat(ids(RecipeFilters(lastMade = LastMadeFilter.Never))).containsExactly("never")
        assertThat(ids(RecipeFilters(lastMade = LastMadeFilter.NotInTheLastMonth))).containsExactly("slow", "never")
    }

    @Test
    fun organizersAnyAndAll() {
        assertThat(ids(RecipeFilters(tags = OrganizerFilter(setOf("t1", "t2"))))).containsExactly("quick", "slow")
        assertThat(ids(RecipeFilters(tags = OrganizerFilter(setOf("t1", "t2"), matchAll = true)))).containsExactly("slow")
        assertThat(ids(RecipeFilters(categories = OrganizerFilter(setOf("c1")), tools = OrganizerFilter(setOf("w1")))))
            .containsExactly("never")
        assertThat(ids(RecipeFilters(addedBy = setOf("u2")))).containsExactly("never")
    }

    @Test
    fun ingredientsAreIgnoredOnTheDevice() {
        assertThat(ids(RecipeFilters(foods = OrganizerFilter(setOf("f1"))))).containsExactly("quick", "slow", "never")
    }

    @Test
    fun sortingPutsMissingValuesLastEitherWay() {
        assertThat(ids(sort = RecipeSort(RecipeSortKey.TotalTime))).containsExactly("quick", "slow", "never")
        assertThat(ids(sort = RecipeSort(RecipeSortKey.TotalTime, reversed = true))).containsExactly("slow", "quick", "never")
        assertThat(ids(sort = RecipeSort(RecipeSortKey.Rating))).containsExactly("quick", "slow", "never")
    }

    @Test
    fun aCookbookFilterMustMatchToo() {
        val result = LocalRecipeFilter.apply(
            library, RecipeQuery(RecipeFilters(tags = OrganizerFilter(setOf("t1")))), emptySet(), now,
            cookbookFilters = RecipeFilters(readyIn = ReadyIn.OverAnHour),
        ).map { it.recipe.id }
        assertThat(result).containsExactly("slow")
    }
}
