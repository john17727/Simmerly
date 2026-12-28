package dev.juanrincon.opensimmer.recipes.data.query

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.isFalse
import dev.juanrincon.opensimmer.recipes.data.remote.dto.QueryFilterPartDto
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSort
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant

class RecipeQueryFilterTest {

    private val me = "user-1"
    private val cutoff = "2026-11-18T00:00:00Z"

    private fun build(filters: RecipeFilters) = RecipeQueryFilter.build(filters, me, cutoff)

    // region build

    @Test
    fun noFiltersBuildsNoQueryFilter() {
        assertThat(build(RecipeFilters())).isNull()
    }

    @Test
    fun everyFilterBuildsItsClauseJoinedByAnd() {
        val filters = RecipeFilters(
            favoritesOnly = true,
            readyIn = ReadyIn.Within30,
            minRating = MinRating.Four,
            lastMade = LastMadeFilter.NotInTheLastMonth,
            categories = OrganizerFilter(setOf("c2", "c1")),
            foods = OrganizerFilter(setOf("f1"), matchAll = true),
            tags = OrganizerFilter(setOf("t1")),
            tools = OrganizerFilter(setOf("w1")),
            addedBy = setOf("u2"),
        )
        assertThat(build(filters)).isEqualTo(
            """favorited_by.id = "user-1" AND total_time_seconds <= 1800 AND rating >= 4 AND """ +
                """(last_made <= "$cutoff" OR last_made IS NULL) AND """ +
                """recipe_category.id IN ["c1", "c2"] AND recipe_ingredient.food.id CONTAINS ALL ["f1"] AND """ +
                """tags.id IN ["t1"] AND tools.id IN ["w1"] AND user_id IN ["u2"]"""
        )
    }

    @Test
    fun overAnHourAndNeverMadeUseTheirOwnComparisons() {
        val filters = RecipeFilters(readyIn = ReadyIn.OverAnHour, lastMade = LastMadeFilter.Never)
        assertThat(build(filters)).isEqualTo("total_time_seconds > 3600 AND last_made IS NULL")
    }

    // endregion

    // region parse

    private fun part(
        attribute: String,
        operator: String,
        value: JsonElement,
        logical: String? = null,
        left: String? = null,
        right: String? = null,
    ) = QueryFilterPartDto(left, right, logical, attribute, operator, value)

    private fun str(value: String) = JsonPrimitive(value)
    private fun list(vararg values: String) = JsonArray(values.map { JsonPrimitive(it) })

    @Test
    fun anEmptyFilterParsesToNoFilters() {
        assertThat(RecipeQueryFilter.parse(emptyList(), me)).isEqualTo(RecipeFilters())
    }

    @Test
    fun whatBuildWritesParsesBackToTheSameFilters() {
        val parts = listOf(
            part("favorited_by.id", "=", str(me)),
            part("total_time_seconds", "<=", str("1800"), "AND"),
            part("rating", ">=", str("4"), "AND"),
            part("last_made", "<=", str($$"$NOW-30d"), "AND", left = "("),
            part("last_made", "IS", str("NULL"), "OR", right = ")"),
            part("recipe_category.id", "IN", list("c1", "c2"), "AND"),
            part("recipe_ingredient.food.id", "CONTAINS ALL", list("f1"), "AND"),
            part("tags.id", "IN", list("t1"), "AND"),
            part("tools.id", "IN", list("w1"), "AND"),
            part("user_id", "IN", list("u2"), "AND"),
        )
        assertThat(RecipeQueryFilter.parse(parts, me)).isEqualTo(
            RecipeFilters(
                favoritesOnly = true,
                readyIn = ReadyIn.Within30,
                minRating = MinRating.Four,
                lastMade = LastMadeFilter.NotInTheLastMonth,
                categories = OrganizerFilter(setOf("c1", "c2")),
                foods = OrganizerFilter(setOf("f1"), matchAll = true),
                tags = OrganizerFilter(setOf("t1")),
                tools = OrganizerFilter(setOf("w1")),
                addedBy = setOf("u2"),
            )
        )
    }

    @Test
    fun anOrAcrossDifferentFiltersIsAdvanced() {
        val parts = listOf(
            part("tags.id", "IN", list("t1")),
            part("rating", ">=", str("5"), "OR"),
        )
        assertThat(RecipeQueryFilter.parse(parts, me)).isNull()
    }

    @Test
    fun aGroupThatIsNotTheLastMadePatternIsAdvanced() {
        val parts = listOf(
            part("tags.id", "IN", list("t1"), left = "("),
            part("rating", ">=", str("5"), "OR", right = ")"),
            part("total_time_seconds", ">", str("2700"), "AND"),
        )
        assertThat(RecipeQueryFilter.parse(parts, me)).isNull()
    }

    @Test
    fun aTimeOrRatingTheSheetDoesNotOfferIsAdvanced() {
        assertThat(RecipeQueryFilter.parse(listOf(part("total_time_seconds", "<=", str("2700"))), me)).isNull()
        assertThat(RecipeQueryFilter.parse(listOf(part("rating", ">", str("4"))), me)).isNull()
    }

    @Test
    fun someoneElsesFavoritesAreAdvanced() {
        assertThat(RecipeQueryFilter.parse(listOf(part("favorited_by.id", "=", str("u9"))), me)).isNull()
    }

    @Test
    fun anUnknownFieldIsAdvanced() {
        assertThat(RecipeQueryFilter.parse(listOf(part("household_id", "IN", list("h1"))), me)).isNull()
    }

    @Test
    fun theSameFieldTwiceIsAdvanced() {
        val parts = listOf(
            part("tags.id", "IN", list("t1")),
            part("tags.id", "IN", list("t2"), "AND"),
        )
        assertThat(RecipeQueryFilter.parse(parts, me)).isNull()
    }

    // endregion

    // region params and key

    @Test
    fun paramsCarrySortSeedCookbookAndSearch() {
        val clock = object : Clock { override fun now() = Instant.parse("2026-12-18T00:00:00Z") }
        val query = RecipeQuery(
            filters = RecipeFilters(lastMade = LastMadeFilter.NotInTheLastMonth),
            sort = RecipeSort(RecipeSortKey.Random, seed = "abc"),
            cookbookId = "cb1",
            search = "  soup ",
        )
        val params = RecipeQueryParams.from(query, me, clock)
        assertThat(params.orderBy).isEqualTo("random")
        assertThat(params.paginationSeed).isEqualTo("abc")
        assertThat(params.cookbook).isEqualTo("cb1")
        assertThat(params.search).isEqualTo("soup")
        assertThat(params.queryFilter)
            .isEqualTo("""(last_made <= "2026-11-18T00:00:00Z" OR last_made IS NULL)""")
    }

    @Test
    fun reversingASortFlipsItsDefaultDirection() {
        assertThat(RecipeQueryParams.from(RecipeQuery(sort = RecipeSort(RecipeSortKey.Name)), me).orderDirection)
            .isEqualTo("asc")
        assertThat(
            RecipeQueryParams.from(RecipeQuery(sort = RecipeSort(RecipeSortKey.Name, reversed = true)), me)
                .orderDirection
        ).isEqualTo("desc")
        assertThat(RecipeQueryParams.from(RecipeQuery(), me).orderBy).isEqualTo("created_at")
    }

    @Test
    fun theKeyIgnoresTheOrderIdsWerePicked() {
        val a = RecipeQuery(filters = RecipeFilters(tags = OrganizerFilter(setOf("t1", "t2"))))
        val b = RecipeQuery(filters = RecipeFilters(tags = OrganizerFilter(linkedSetOf("t2", "t1"))))
        assertThat(a.key()).isEqualTo(b.key())
        val all = RecipeQuery(filters = RecipeFilters(tags = OrganizerFilter(setOf("t1", "t2"), matchAll = true)))
        assertThat(all.key()).isNotEqualTo(a.key())
    }

    @Test
    fun onlyThePlainListIsDefault() {
        assertThat(RecipeQuery().isDefault).isTrue()
        assertThat(RecipeQuery(search = "x").isDefault).isFalse()
        assertThat(RecipeQuery(cookbookId = "c").isDefault).isFalse()
        assertThat(RecipeQuery(sort = RecipeSort(RecipeSortKey.Name)).isDefault).isFalse()
    }

    // endregion
}
