package dev.juanrincon.opensimmer.recipes.presentation.library

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookState
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksState
import dev.juanrincon.opensimmer.cookbooks.presentation.previewCookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.previewRecipePages
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutSettings
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.fittingCount
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The bar above the recipes on foldables (narrower windows) and desktop. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class RecipeLibraryFilterBarTest {

    private val events = mutableListOf<RecipeListIntent>()
    private val filters = RecipeFilters(
        readyIn = ReadyIn.Within30,
        categories = OrganizerFilter(setOf("c1")),
        tags = OrganizerFilter(setOf("t1")),
    )

    /** Paging collects the recipes on Main. */
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun ComposeUiTest.show(
        library: RecipeLibraryState = RecipeLibraryState(),
        filters: RecipeFilters = RecipeFilters(),
        shortcuts: List<RecipeShortcut> = ShortcutKeys.defaults,
    ) = setContent {
        val cookbook = previewCookbook()
        OpenSimmerTheme {
            RecipeLibraryScreen(
                library = library,
                cookbooks = CookbooksState(mine = listOf(cookbook), loaded = true),
                libraryCount = 14,
                bookState = CookbookState(cookbook = cookbook, loaded = true).takeIf { library.selection != null },
                listState = RecipeListState(
                    query = RecipeQuery(filters = filters),
                    resultCount = 5,
                    libraryCount = 14,
                    organizers = mapOf(
                        OrganizerGroup.Categories to listOf(Organizer("c1", "Dinner")),
                        OrganizerGroup.Tags to listOf(Organizer("t1", "Weeknight")),
                    ),
                    shortcuts = RecipeShortcutSettings(shortcuts),
                ),
                recipes = previewRecipePages("Miso Salmon", "Shakshuka"),
                selectedRecipeId = "",
                onCookbooksEvent = {}, onBookEvent = {}, onListEvent = { events += it }, onRecipeSelected = {},
                onSearchClicked = {}, onChangeFilters = {}, onIngredientsOffline = {}, onPasteLink = {},
                dialog = null, onDialogChange = {},
                snackbarHostState = remember { SnackbarHostState() },
                // On desktop the library is only the list pane, 712dp wide.
                modifier = if (isTwoPaneWidth()) Modifier.requiredWidth(712.dp) else Modifier,
            )
        }
    }

    @Test
    fun desktopShowsTheCountAndSortEvenWithNothingFiltered() = runDesktopComposeUiTest(1440, 920) {
        show()
        // Once in the library column, once above the list.
        onAllNodesWithText("14 recipes").assertCountEquals(2)
        onNodeWithText("Newest first").assertIsDisplayed()
        onAllNodesWithText("Ingredients").assertCountEquals(0)
        onAllNodesWithText("Clear all").assertCountEquals(0)
    }

    @Test
    fun aFilterNoShortcutShowsHasAChipThatRemovesIt() = runDesktopComposeUiTest(1440, 920) {
        show(filters = filters)
        onNodeWithText("5 of 14 recipes").assertIsDisplayed()
        onNodeWithText("Save as cookbook").assertIsDisplayed()
        onNodeWithText("Dinner").performClick()
        assertEquals<List<RecipeListIntent>>(
            listOf(RecipeListIntent.OnFiltersChanged(filters.copy(categories = OrganizerFilter()))),
            events,
        )
    }

    @Test
    fun aShortcutThatDoesNotFitShowsAsAChipWhileItIsOn() = runDesktopComposeUiTest(900, 800) {
        val long = RecipeShortcut(
            ShortcutKeys.organizer(OrganizerGroup.Categories, "c1"),
            label = "Something for the whole family on a Sunday",
        )
        show(filters = filters, shortcuts = listOf(RecipeShortcut(ShortcutKeys.QUICK), long))
        onAllNodesWithText(long.label!!).assertCountEquals(0)
        onNodeWithText("Dinner").assertIsDisplayed()
        onNodeWithText("Newest first").assertIsDisplayed()
    }

    @Test
    fun theFiltersButtonOpensAndClosesThePane() = runDesktopComposeUiTest(900, 800) {
        val library = RecipeLibraryState()
        show(library, filters)
        onNodeWithContentDescription("All filters, 3 on").performClick()
        assertEquals<LibraryPane>(LibraryPane.Filters, library.pane)
        onNodeWithContentDescription("All filters, 3 on").performClick()
        assertEquals<LibraryPane>(LibraryPane.Library, library.pane)
    }

    @Test
    fun rightClickingAShortcutOpensItsMenu() = runDesktopComposeUiTest(1440, 920) {
        show()
        onNodeWithText("Favorites").performMouseInput { rightClick() }
        onNodeWithText("Remove from shortcuts").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun insideACookbookThereIsNoSave() = runDesktopComposeUiTest(1440, 920) {
        show(RecipeLibraryState(selection = "1"), filters)
        onNodeWithText("5 of 14 recipes in this cookbook").assertIsDisplayed()
        onNodeWithText("Clear filters").assertIsDisplayed()
        onAllNodesWithText("Save as cookbook").assertCountEquals(0)
    }

    @Test
    fun shortcutsAreLeftOutFromTheEnd() {
        assertEquals(3, fittingCount(listOf(50, 50, 50), available = 166, gap = 8))
        assertEquals(2, fittingCount(listOf(50, 50, 50), available = 165, gap = 8))
        // A later one that would fit doesn't jump the line.
        assertEquals(1, fittingCount(listOf(50, 90, 10), available = 100, gap = 8))
        assertEquals(0, fittingCount(listOf(50), available = 40, gap = 8))
    }
}
