package dev.juanrincon.opensimmer.search.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanRepository
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.search.presentation.orbit.ItemResult
import dev.juanrincon.opensimmer.search.presentation.orbit.ListResult
import dev.juanrincon.opensimmer.search.presentation.orbit.PlanResult
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchIntent
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchScope
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchSideEffect
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchState
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingList
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.toItemUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Searches recipes, shopping lists, their items and the meal plan at once. What's saved on this
 * device answers while typing; recipes are also looked up on the server, which knows the ones that
 * were never loaded here and looks beyond their names.
 */
class SearchViewModel(
    private val recipes: RecipeRepository,
    private val shoppingLists: ShoppingListRepository,
    private val mealPlans: MealPlanRepository,
    private val settings: SettingsRepository,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : OrbitContainerHost<SearchState, SearchState, SearchSideEffect>, ViewModel() {

    private val query = MutableStateFlow("")
    private val serverMatches = MutableStateFlow(ServerMatches())

    override val container: OrbitContainer<SearchState, SearchState, SearchSideEffect> =
        orbitContainer(initialState = SearchState()) {
            search()
            searchServer()
            loadRecent()
        }

    // Concrete, non-generic accessor for Swift — see WelcomeViewModel for why this is needed.
    @Suppress("unused") // Used from Swift
    val stateFlow: StateFlow<SearchState> get() = container.stateFlow

    fun onEvent(event: SearchIntent) {
        when (event) {
            SearchIntent.Opened -> {
                // Failures don't matter here: what's saved is searched either way.
                intent { shoppingLists.refreshListsIfStale() }
                intent {
                    val today = today()
                    mealPlans.refresh(today, today.plus(PLAN_AHEAD_DAYS, DateTimeUnit.DAY))
                }
            }

            SearchIntent.Closed -> intent {
                query.value = ""
                reduce { state.copy(query = "", scope = SearchScope.All) }
            }

            is SearchIntent.QueryChanged -> intent {
                query.value = event.query
                reduce { state.copy(query = event.query) }
            }

            is SearchIntent.ScopeSelected -> intent { reduce { state.copy(scope = event.scope) } }

            SearchIntent.Submitted -> intent {
                val text = state.query.trim()
                if (text.isNotEmpty()) recipes.recordSearchQuery(text)
            }
        }
    }

    private fun search() = intent {
        val today = today()
        val saved: Flow<Saved> = combine(
            recipes.observeAllRecipes().onStart { emit(emptyList()) },
            shoppingLists.observeLists().map { it.orEmpty() }.onStart { emit(emptyList()) },
            mealPlans.observeCached(
                today.minus(PLAN_BEHIND_DAYS, DateTimeUnit.DAY),
                today.plus(PLAN_FAR_DAYS, DateTimeUnit.DAY),
            ).onStart { emit(emptyList()) },
            settings.observe().map { it.amountFormat }.distinctUntilChanged(),
        ) { recipes, lists, plans, format -> Saved(recipes, lists, plans, format) }
        combine(saved, query.map { it.trim() }.distinctUntilChanged(), serverMatches) { from, text, server ->
            if (text.isEmpty()) Results() else from.matching(text, server, today)
        }.distinctUntilChanged().collect { found ->
            reduce {
                state.copy(recipes = found.recipes, lists = found.lists, items = found.items, plans = found.plans)
            }
        }
    }

    private fun searchServer() = intent {
        query.map { it.trim() }.distinctUntilChanged().collectLatest { text ->
            if (text.isEmpty()) {
                reduce { state.copy(isSearching = false, isOffline = false) }
                return@collectLatest
            }
            reduce { state.copy(isSearching = true) }
            delay(TYPING_PAUSE)
            recipes.searchRecipes(text).fold(
                ifLeft = { reduce { state.copy(isSearching = false, isOffline = true) } },
                ifRight = { ids ->
                    serverMatches.value = ServerMatches(text, ids)
                    reduce { state.copy(isSearching = false, isOffline = false) }
                },
            )
        }
    }

    private fun loadRecent() = intent {
        combine(
            recipes.observeRecentlyViewed().onStart { emit(emptyList()) },
            recipes.observeRecentSearchQueries().onStart { emit(emptyList()) },
        ) { viewed, queries -> viewed to queries }.collect { [viewed, queries] ->
            reduce { state.copy(recentRecipes = viewed, recentQueries = queries) }
        }
    }

    private fun today(): LocalDate = clock.todayIn(zone())

    /** The recipes the server found for [query], best first. */
    private data class ServerMatches(val query: String = "", val recipeIds: List<String> = emptyList())

    private data class Results(
        val recipes: List<RecipeSummary> = emptyList(),
        val lists: List<ListResult> = emptyList(),
        val items: List<ItemResult> = emptyList(),
        val plans: List<PlanResult> = emptyList(),
    )

    private data class Saved(
        val recipes: List<RecipeSummary>,
        val lists: List<ShoppingList>,
        val plans: List<MealPlanEntry>,
        val format: AmountFormat,
    ) {
        fun matching(text: String, server: ServerMatches, today: LocalDate): Results {
            val words = text.lowercase().split(' ').filter { it.isNotEmpty() }
            return Results(
                recipes = matchingRecipes(text, words, server),
                lists = lists.filter { words.allIn(it.name) }.sortedBy { !it.name.startsWith(text, ignoreCase = true) }
                    .map { list -> ListResult(list.id, list.name, list.items.size, list.items.count { it.checked }) },
                items = matchingItems(words),
                plans = matchingPlans(words, today),
            )
        }

        private fun matchingRecipes(text: String, words: List<String>, server: ServerMatches): List<RecipeSummary> {
            val [named, others] = recipes.partition { words.allIn(it.name) }
            // The server's own finds follow: a word in the description or an ingredient.
            val found = if (server.query == text) {
                val byId = others.associateBy { it.id }
                server.recipeIds.mapNotNull { byId[it] }
            } else emptyList()
            return named.sortedWith(
                compareBy<RecipeSummary>({ !it.name.startsWith(text, ignoreCase = true) }, { it.name.lowercase() })
            ) + found
        }

        private fun matchingItems(words: List<String>): List<ItemResult> = lists.flatMap { list ->
            list.items
                .filter { item ->
                    words.allIn(listOfNotNull(item.food?.name, item.food?.pluralName, item.note).joinToString(" "))
                }
                .map { item ->
                    val shown = item.toItemUi(list, format)
                    val note = shown.note?.text()
                    ItemResult(
                        id = item.id,
                        listId = list.id,
                        listName = list.name,
                        quantity = shown.quantityText.text(),
                        name = shown.name.text() + if (note != null) ", $note" else "",
                        checked = item.checked,
                    )
                }
        }.sortedBy { it.checked }

        /** Today and what's ahead first, then what was cooked, latest first. */
        private fun matchingPlans(words: List<String>, today: LocalDate): List<PlanResult> {
            val [past, ahead] = plans
                .filter { words.allIn(it.recipe?.name ?: "${it.title} ${it.text}") }
                .partition { (it.endDate ?: it.date) < today }
            return (ahead.sortedWith(compareBy<MealPlanEntry>({ it.date }, { it.type })) + past.sortedByDescending { it.date }).map {
                PlanResult(it.id, it.date, it.isWholeWeek, it.type, it.recipe?.name ?: it.title.ifBlank { it.text })
            }
        }

        private fun List<String>.allIn(text: String) = all { text.contains(it, ignoreCase = true) }

        private fun UiText.text(): String = (this as? UiText.Dynamic)?.text.orEmpty()
    }

    private companion object {
        /** Long enough that a word is typed before the server is asked. */
        val TYPING_PAUSE = 300.milliseconds
        const val PLAN_AHEAD_DAYS = 27
        const val PLAN_BEHIND_DAYS = 60
        const val PLAN_FAR_DAYS = 365
    }
}
