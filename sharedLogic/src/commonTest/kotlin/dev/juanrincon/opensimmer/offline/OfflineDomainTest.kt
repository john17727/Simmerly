package dev.juanrincon.opensimmer.offline

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.domain.PlannedRecipe
import dev.juanrincon.opensimmer.offline.domain.OfflineEstimate
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipe
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.offline.domain.OfflineTargets
import dev.juanrincon.opensimmer.offline.domain.formatBytes
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class OfflineDomainTest {

    // region targets

    @Test
    fun thePlanWindowRunsFromThisWeeksFirstDayThroughTheEndOfNextWeek() {
        // Wednesday 2026-12-09, weeks starting Monday.
        val window = OfflineTargets.planWindow(LocalDate(2026, 12, 9), DayOfWeek.MONDAY)
        assertThat(window.start).isEqualTo(LocalDate(2026, 12, 7))
        assertThat(window.endInclusive).isEqualTo(LocalDate(2026, 12, 20))
    }

    @Test
    fun onTheFirstDayOfTheWeekThePlanWindowStartsToday() {
        val window = OfflineTargets.planWindow(LocalDate(2026, 12, 7), DayOfWeek.MONDAY)
        assertThat(window.start).isEqualTo(LocalDate(2026, 12, 7))
    }

    @Test
    fun plannedAndFavoritesSkipsNotesAndExcludedRecipes() {
        val planned = listOf(entry(recipeId = "a"), entry(recipeId = null), entry(recipeId = "b"), entry(recipeId = "a"))
        val targets = OfflineTargets.plannedAndFavorites(planned, favorites = listOf("c", "d"), excluded = listOf("b", "d"))
        assertThat(targets).containsExactlyInAnyOrder("a", "c")
    }

    @Test
    fun allIsEveryServerRecipeButTheExcludedOnes() {
        assertThat(OfflineTargets.all(listOf("a", "b", "c"), excluded = listOf("b")))
            .containsExactlyInAnyOrder("a", "c")
    }

    // endregion

    // region estimate

    @Test
    fun beforeAnythingIsSavedTheEstimateUsesTheDefaults() {
        val estimate = OfflineRecipes.estimate(10, emptyList(), OfflinePhotos.Full)
        assertThat(estimate.bytesFor(10, OfflinePhotos.Full))
            .isEqualTo(10 * (OfflineEstimate.DEFAULT_TEXT_BYTES + OfflineEstimate.DEFAULT_FULL_PHOTO_BYTES))
        assertThat(estimate.bytesFor(10, OfflinePhotos.None)).isEqualTo(10 * OfflineEstimate.DEFAULT_TEXT_BYTES)
    }

    @Test
    fun theEstimateAveragesWhatIsSavedAndScalesTheOtherPhotoSize() {
        val saved = listOf(saved(text = 30_000, photo = 1_000_000), saved(text = 50_000, photo = 3_000_000))
        val estimate = OfflineRecipes.estimate(4, saved, OfflinePhotos.Full)
        assertThat(estimate.textBytesPerRecipe).isEqualTo(40_000L)
        assertThat(estimate.photoBytesPerRecipe[OfflinePhotos.Full]).isEqualTo(2_000_000L)
        assertThat(estimate.photoBytesPerRecipe[OfflinePhotos.Smaller])
            .isEqualTo(2_000_000L * OfflineEstimate.DEFAULT_SMALL_PHOTO_BYTES / OfflineEstimate.DEFAULT_FULL_PHOTO_BYTES)
    }

    @Test
    fun recipesStillDownloadingDoNotCountTowardTheEstimate() {
        val rows = listOf(saved(text = 10, photo = 10, status = OfflineRecipeStatus.Downloading))
        val estimate = OfflineRecipes.estimate(1, rows, OfflinePhotos.Full)
        assertThat(estimate.textBytesPerRecipe).isEqualTo(OfflineEstimate.DEFAULT_TEXT_BYTES)
    }

    // endregion

    @Test
    fun bytesAreWrittenTheWayPhonesReportStorage() {
        assertThat(formatBytes(0)).isEqualTo("0 MB")
        assertThat(formatBytes(400)).isEqualTo("1 KB")
        assertThat(formatBytes(42_000)).isEqualTo("42 KB")
        assertThat(formatBytes(2_600_000)).isEqualTo("2.6 MB")
        assertThat(formatBytes(42_000_000)).isEqualTo("42 MB")
        assertThat(formatBytes(123_456_789)).isEqualTo("123 MB")
        assertThat(formatBytes(1_340_000_000)).isEqualTo("1.3 GB")
    }

    private fun entry(recipeId: String?) = MealPlanEntry(
        id = 1,
        groupId = "g",
        userId = "u",
        date = LocalDate(2026, 12, 9),
        endDate = null,
        type = MealType.Dinner,
        title = "",
        text = "",
        recipe = recipeId?.let { PlannedRecipe(it, "Recipe $it", 4.0, "") },
        recipeScale = 1.0,
    )

    private fun saved(text: Long, photo: Long, status: OfflineRecipeStatus = OfflineRecipeStatus.Saved) =
        OfflineRecipe("id", "Recipe", status, text, photo, image = "")
}
