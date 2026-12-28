package dev.juanrincon.opensimmer.recipes.share

import arrow.core.Either
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.imports.FakeRecipeImporter
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareIntent
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareState
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareViewModel
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareBanner
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareParts
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareSpan
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareStep
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeShareViewModelTest {

    private val repository = FakeRecipeShareRepository()
    private val importer = FakeRecipeImporter()
    private lateinit var viewModel: RecipeShareViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = RecipeShareViewModel(
            recipeId = "recipe-1",
            repository = repository,
            importer = importer,
            clock = object : Clock {
                override fun now() = Instant.parse("2026-12-23T12:00:00Z")
            },
            zone = { TimeZone.UTC },
            onlineCheckMillis = 5,
        )
    }

    @AfterTest
    fun tearDown() {
        viewModel.onEvent(RecipeShareIntent.Closed)
        Dispatchers.resetMain()
    }

    /** Orbit runs intents on its own dispatcher, so this waits in real time. */
    private suspend fun awaitState(predicate: (RecipeShareState) -> Boolean): RecipeShareState =
        withContext(Dispatchers.Default) { withTimeout(5.seconds) { viewModel.stateFlow.first(predicate) } }

    private suspend fun open(vararg ids: String): RecipeShareState {
        repository.linksResult = ids.map { aShareLink(it) }.right()
        viewModel.onEvent(RecipeShareIntent.Opened)
        return awaitState { it.step != ShareStep.Loading }
    }

    @Test
    fun opensOnWhatIsMostUseful() = runTest {
        assertThat(open().step).isEqualTo(ShareStep.New)
        viewModel.onEvent(RecipeShareIntent.Closed)
    }

    @Test
    fun oneLinkOpensOnIt() = runTest {
        val state = open("a")
        assertThat(state.step).isEqualTo(ShareStep.Ready)
        assertThat(state.current?.until).isEqualTo("Jan 22, 2027")
        assertThat(state.current?.created).isEqualTo(uiText(StringKey.ShareLinkCreatedOn, "Nov 30"))
    }

    @Test
    fun severalLinksOpenOnTheList() = runTest {
        assertThat(open("a", "b").step).isEqualTo(ShareStep.List)
    }

    @Test
    fun offlineOpensOnTextAndComesBackByItself() = runTest {
        repository.linksResult = Either.Left(RecipesError.FetchError)
        importer.reachable = false
        viewModel.onEvent(RecipeShareIntent.Opened)
        val offline = awaitState { it.isOffline }
        assertThat(offline.tab).isEqualTo(ShareTab.Text)

        repository.linksResult = listOf(aShareLink("a")).right()
        importer.reachable = true
        val online = awaitState { !it.isOffline }
        assertThat(online.tab).isEqualTo(ShareTab.Text)
        assertThat(online.step).isEqualTo(ShareStep.Ready)
    }

    @Test
    fun aServerErrorStillOffersToMakeALink() = runTest {
        repository.linksResult = Either.Left(RecipesError.FetchError)
        viewModel.onEvent(RecipeShareIntent.Opened)
        val state = awaitState { it.step == ShareStep.New }
        assertThat(state.isOffline).isFalse()
        assertThat(state.tab).isEqualTo(ShareTab.Link)
    }

    @Test
    fun createsForThirtyDaysUnlessAnotherSpanIsChosen() = runTest {
        assertThat(open().lastDayLabel).isEqualTo("Friday, January 22, 2027")
        viewModel.onEvent(RecipeShareIntent.CreateLink)
        assertThat(awaitState { it.step == ShareStep.Ready }.currentId).isEqualTo("new")

        viewModel.onEvent(RecipeShareIntent.MoreClicked)
        awaitState { it.step == ShareStep.New }
        viewModel.onEvent(RecipeShareIntent.SpanSelected(ShareSpan.Day))
        assertThat(awaitState { it.span == ShareSpan.Day }.lastDayLabel).isEqualTo("Thursday, December 24")
        viewModel.onEvent(RecipeShareIntent.DatePicked(LocalDate(2027, 1, 10)))
        assertThat(awaitState { it.span == ShareSpan.PickedDate }.pickedDateLabel).isEqualTo("Jan 10")
        viewModel.onEvent(RecipeShareIntent.CreateLink)
        awaitState { it.links.size == 2 }

        assertThat(repository.createdUntil).containsExactly(LocalDate(2027, 1, 22), LocalDate(2027, 1, 10))
    }

    @Test
    fun aFailedCreateSaysSoAndCanBeRetried() = runTest {
        open()
        repository.createResult = Either.Left(RecipesError.UpdateError)
        viewModel.onEvent(RecipeShareIntent.CreateLink)
        assertThat(awaitState { it.createFailed }.isCreating).isFalse()

        repository.createResult = aShareLink("new").right()
        viewModel.onEvent(RecipeShareIntent.CreateLink)
        assertThat(awaitState { it.step == ShareStep.Ready }.createFailed).isFalse()
    }

    @Test
    fun turningOffMovesToWhatIsLeft() = runTest {
        open("a", "b")
        viewModel.onEvent(RecipeShareIntent.TurnOffRequested("a"))
        viewModel.onEvent(RecipeShareIntent.TurnOffConfirmed)
        val one = awaitState { it.links.size == 1 }
        assertThat(one.step).isEqualTo(ShareStep.Ready)
        assertThat(one.currentId).isEqualTo("b")
        assertThat(one.banner).isEqualTo(ShareBanner.LinkTurnedOff)
        assertThat(one.turningOffId).isNull()

        viewModel.onEvent(RecipeShareIntent.TurnOffRequested("b"))
        viewModel.onEvent(RecipeShareIntent.TurnOffConfirmed)
        assertThat(awaitState { it.links.isEmpty() }.step).isEqualTo(ShareStep.New)
        assertThat(repository.turnedOff).containsExactly("a", "b")
    }

    @Test
    fun aFailedTurnOffKeepsTheLinkAndTheQuestion() = runTest {
        open("a")
        repository.turnOffResult = Either.Left(RecipesError.DeleteError)
        viewModel.onEvent(RecipeShareIntent.TurnOffRequested("a"))
        viewModel.onEvent(RecipeShareIntent.TurnOffConfirmed)
        val state = awaitState { it.turnOffFailed }
        assertThat(state.links.size).isEqualTo(1)
        assertThat(state.turningOffId).isEqualTo("a")
    }

    @Test
    fun ingredientsOrStepsAlwaysStayIn() = runTest {
        open()
        viewModel.onEvent(RecipeShareIntent.ToggleIngredients)
        awaitState { !it.parts.ingredients }
        viewModel.onEvent(RecipeShareIntent.ToggleSteps)
        viewModel.onEvent(RecipeShareIntent.ToggleOriginalLink)
        val state = awaitState { !it.parts.originalLink }
        assertThat(state.parts).isEqualTo(ShareParts(ingredients = false, steps = true, originalLink = false))
    }

    @Test
    fun warnsAboutAHomeServer() = runTest {
        repository.host = "mealie.home.lan"
        assertThat(open().onHomeNetwork).isTrue()
    }
}
