package dev.juanrincon.opensimmer.recipes.presentation.search

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeCard
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeCardSkeleton
import dev.juanrincon.opensimmer.recipes.presentation.search.orbit.RecipeSearchIntent
import dev.juanrincon.opensimmer.recipes.presentation.search.orbit.RecipeSearchState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.orbitmvi.orbit.compose.collectAsState
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_clear
import opensimmer.shared.generated.resources.search_dismiss_search
import opensimmer.shared.generated.resources.search_recently_viewed
import opensimmer.shared.generated.resources.search_search_recipes

@Composable
fun RecipeSearchRoute(
    onRecipeSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    viewModel: RecipeSearchViewModel = koinViewModel()
) {
    val state by viewModel.collectAsState()
    RecipeSearchScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onRecipeSelected = onRecipeSelected,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        sharedTransitionScope = sharedTransitionScope,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecipeSearchScreen(
    state: RecipeSearchState,
    onEvent: (RecipeSearchIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
) {
    val textFieldState = rememberTextFieldState(state.searchQuery)
    val searchBarState = rememberContainedSearchBarState()
    val scope = rememberCoroutineScope()
    val appBarWithSearchColors =
        SearchBarDefaults.appBarWithSearchColors(
            searchBarColors = SearchBarDefaults.containedColors(state = searchBarState)
        )
    val inputField = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            colors = appBarWithSearchColors.searchBarColors.inputFieldColors,
            onSearch = {
                onEvent(
                    RecipeSearchIntent.OnQuerySubmitted(textFieldState.text.toString())
                )
                scope.launch { searchBarState.animateToCollapsed() }
            },
            placeholder = { Text(stringResource(Res.string.search_search_recipes)) },
            leadingIcon = {
                if (searchBarState.currentValue == SearchBarValue.Expanded) {
                    IconButton(onClick = { scope.launch { searchBarState.animateToCollapsed() } }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = stringResource(Res.string.search_dismiss_search)
                        )
                    }
                } else {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                }
            },
            trailingIcon = if (textFieldState.text.isNotEmpty()) {
                {
                    IconButton(onClick = {
                        textFieldState.edit { replace(0, length, "") }
                        onEvent(RecipeSearchIntent.OnQuerySubmitted(""))
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.common_clear))
                    }
                }
            } else null
        )
    }

    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { query -> currentOnEvent(RecipeSearchIntent.OnQueryChanged(query)) }
    }

    val suggestions = remember(state.recipes, state.searchQuery) { state.suggestions }
    val results = remember(state.recipes, state.submittedQuery) { state.results }

    Scaffold(
        topBar = {
            AppBarWithSearch(
                state = searchBarState,
                inputField = inputField,
                colors = appBarWithSearchColors,
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.common_back))
                    }
                }
            )
            ExpandedFullScreenContainedSearchBar(
                state = searchBarState,
                colors = appBarWithSearchColors.searchBarColors,
                inputField = inputField,
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (state.searchQuery.isEmpty()) {
                        items(state.recentQueries, key = { it }) { query ->
                            ListItem(
                                onClick = { textFieldState.edit { replace(0, length, query) } },
                                leadingContent = {
                                    Icon(Icons.Rounded.History, contentDescription = null)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(query)
                            }
                        }
                    } else {
                        items(suggestions, key = { it.id }) { recipe ->
                            ListItem(
                                onClick = { textFieldState.edit { replace(0, length, recipe.name) } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(recipe.name)
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(paddingValues).fillMaxSize()
        ) {
            if (state.submittedQuery.isEmpty()) {
                if (state.recentRecipes.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(Res.string.search_recently_viewed),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
                items(state.recentRecipes, key = { it.id }) { recipe ->
                    RecipeCard(
                        recipe = recipe,
                        onClick = {
                            onEvent(RecipeSearchIntent.OnRecipeViewed(recipe.id))
                            onRecipeSelected(recipe.id)
                        },
                        onFavoriteClick = {
                            onEvent(RecipeSearchIntent.OnFavoriteToggled(recipe.id, it))
                        },
                        sharedTransitionScope = sharedTransitionScope,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (state.isLoading && results.isEmpty()) {
                items(6) {
                    RecipeCardSkeleton(modifier = Modifier.fillMaxWidth())
                }
            } else {
                items(results, key = { it.id }) { recipe ->
                    RecipeCard(
                        recipe = recipe,
                        onClick = {
                            onEvent(RecipeSearchIntent.OnRecipeViewed(recipe.id))
                            onRecipeSelected(recipe.id)
                        },
                        onFavoriteClick = {
                            onEvent(RecipeSearchIntent.OnFavoriteToggled(recipe.id, it))
                        },
                        sharedTransitionScope = sharedTransitionScope,
                        modifier = Modifier.fillMaxWidth().animateItem()
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun RecipeSearchRecentPreview() = SearchPreview(RecipeSearchState(recentRecipes = previewRecipes))

@Preview
@Composable
private fun RecipeSearchResultsPreview() =
    SearchPreview(RecipeSearchState(searchQuery = "salmon", submittedQuery = "salmon", recipes = previewRecipes))

@Preview
@Composable
private fun RecipeSearchLoadingPreview() =
    SearchPreview(RecipeSearchState(isLoading = true, searchQuery = "salmon", submittedQuery = "salmon"))

@Composable
private fun SearchPreview(state: RecipeSearchState) = OpenSimmerTheme {
    RecipeSearchScreen(state = state, onEvent = {}, onRecipeSelected = {}, onNavigateBack = {})
}

private val previewRecipes = listOf("Miso Salmon", "Salmon Tacos", "Shakshuka").map { name ->
    RecipeSummary(
        id = name,
        name = name,
        image = "",
        tags = emptyList(),
        rating = 4.0,
        totalTime = "30 minutes",
        prepTime = null,
        performTime = null,
        description = "",
    )
}
