package dev.juanrincon.opensimmer.recipes.domain.query

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

class ShortcutPolicyTest {

    private val today = 20_000L
    private val dinner = ShortcutKeys.organizer(OrganizerGroup.Categories, "c1")
    private val vegan = ShortcutKeys.organizer(OrganizerGroup.Tags, "t1")

    /** The default row, already stamped today so nothing in it is about to drop. */
    private fun settings(
        shortcuts: List<RecipeShortcut> = ShortcutKeys.defaults.map { it.copy(lastUsedDay = today) },
        usage: Map<String, ShortcutUsage> = emptyMap(),
        autoUpdate: Boolean = true,
    ) = RecipeShortcutSettings(shortcuts = shortcuts, autoUpdate = autoUpdate, usage = usage)

    private fun RecipeShortcutSettings.usedOn(vararg days: Long, key: String = dinner, label: String? = "Dinner") =
        days.fold(this) { settings, day -> ShortcutPolicy.recordUse(settings, mapOf(key to label), day) }

    @Test
    fun aFilterPickedOnThreeDaysInTwoWeeksBecomesAShortcut() {
        val refresh = ShortcutPolicy.refresh(settings().usedOn(today - 10, today - 4, today), today)

        assertThat(refresh.added).containsExactly(RecipeShortcut(dinner, label = "Dinner", isNew = true, lastUsedDay = today))
        assertThat(refresh.settings.shortcuts.last().key).isEqualTo(dinner)
        // Its count is spent: removing it later doesn't bring it straight back.
        assertThat(refresh.settings.usage).isEmpty()
    }

    @Test
    fun pickingItAgainTheSameDayCountsOnce() {
        val refresh = ShortcutPolicy.refresh(settings().usedOn(today, today, today - 1, today - 1), today)
        assertThat(refresh.added).isEmpty()
        assertThat(refresh.settings.usage.getValue(dinner).days).containsExactly(today - 1, today)
    }

    @Test
    fun daysOlderThanTwoWeeksDontCount() {
        val refresh = ShortcutPolicy.refresh(settings().usedOn(today - 20, today - 14, today - 2, today), today)
        assertThat(refresh.added).isEmpty()
        assertThat(refresh.settings.usage.getValue(dinner).days).containsExactly(today - 2, today)
    }

    @Test
    fun aFullRowLearnsNothingButKeepsCounting() {
        val full = settings().copy(shortcuts = settings().shortcuts + RecipeShortcut(ShortcutKeys.TOP_RATED, lastUsedDay = today))
        val refresh = ShortcutPolicy.refresh(full.usedOn(today - 2, today - 1, today), today)
        assertThat(refresh.added).isEmpty()
        assertThat(refresh.settings.usage.getValue(dinner).days.size).isEqualTo(3)
    }

    @Test
    fun withOneSlotTheMostUsedFilterWins() {
        val used = settings()
            .usedOn(today - 3, today - 2, today, key = vegan, label = "Vegan")
            .usedOn(today - 5, today - 3, today - 2, today, key = dinner)
        val refresh = ShortcutPolicy.refresh(used, today)
        assertThat(refresh.added.map { it.key }).containsExactly(dinner)
        assertThat(refresh.settings.usage.keys).isEqualTo(setOf(vegan))
    }

    @Test
    fun anUnpinnedShortcutLeftAloneForAMonthDropsOut() {
        val row = listOf(
            RecipeShortcut(ShortcutKeys.FAVORITES, lastUsedDay = today - 30),
            RecipeShortcut(ShortcutKeys.QUICK, pinned = true, lastUsedDay = today - 90),
            RecipeShortcut(ShortcutKeys.NOT_LATELY, lastUsedDay = today - 29),
        )
        val refresh = ShortcutPolicy.refresh(settings(shortcuts = row), today)
        assertThat(refresh.dropped.map { it.key }).containsExactly(ShortcutKeys.FAVORITES)
        assertThat(refresh.settings.shortcuts.map { it.key }).containsExactly(ShortcutKeys.QUICK, ShortcutKeys.NOT_LATELY)
    }

    @Test
    fun shortcutsFromBeforeLearningStartTheirMonthAtTheFirstRefresh() {
        val refresh = ShortcutPolicy.refresh(RecipeShortcutSettings(), today)
        assertThat(refresh.dropped).isEmpty()
        assertThat(refresh.settings.shortcuts.all { it.lastUsedDay == today }).isTrue()
    }

    @Test
    fun withLearningOffTheRowStaysPut() {
        val off = settings(
            shortcuts = listOf(RecipeShortcut(ShortcutKeys.FAVORITES, lastUsedDay = today - 60)),
            usage = mapOf(dinner to ShortcutUsage("Dinner", listOf(today - 2, today - 1, today))),
            autoUpdate = false,
        )
        assertThat(ShortcutPolicy.recordUse(off, mapOf(vegan to "Vegan"), today)).isEqualTo(off)
        val refresh = ShortcutPolicy.refresh(off, today)
        assertThat(refresh.added).isEmpty()
        assertThat(refresh.dropped).isEmpty()
    }

    @Test
    fun filtersAlreadyInTheRowArentCounted() {
        val recorded = ShortcutPolicy.recordUse(settings(), mapOf(ShortcutKeys.FAVORITES to null), today)
        assertThat(recorded.usage).isEmpty()
    }

    @Test
    fun onlyTheValuesShortcutsUseAreCandidates() {
        val filters = RecipeFilters(
            favoritesOnly = true,
            readyIn = ReadyIn.Within15,
            minRating = MinRating.Four,
            categories = OrganizerFilter(ids = setOf("c1")),
        )
        val candidates = ShortcutKeys.candidates(filters) { _, id -> if (id == "c1") "Dinner" else "" }
        assertThat(candidates).isEqualTo(mapOf(ShortcutKeys.FAVORITES to null, ShortcutKeys.TOP_RATED to null, dinner to "Dinner"))
    }
}
