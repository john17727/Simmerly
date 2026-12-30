package dev.juanrincon.opensimmer.search.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.SelectableChip
import dev.juanrincon.opensimmer.core.presentation.SyncedTextField
import dev.juanrincon.opensimmer.core.presentation.dayTitle
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.weekRangeLabel
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.presentation.label
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.search.presentation.orbit.ItemResult
import dev.juanrincon.opensimmer.search.presentation.orbit.ListResult
import dev.juanrincon.opensimmer.search.presentation.orbit.PlanResult
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchIntent
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchScope
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_clear
import opensimmer.shared.generated.resources.common_items
import opensimmer.shared.generated.resources.common_today
import opensimmer.shared.generated.resources.cookbooks_see_all
import opensimmer.shared.generated.resources.recipes
import opensimmer.shared.generated.resources.search_all
import opensimmer.shared.generated.resources.search_field
import opensimmer.shared.generated.resources.search_item_checked
import opensimmer.shared.generated.resources.search_items
import opensimmer.shared.generated.resources.search_lists
import opensimmer.shared.generated.resources.search_meal_plan
import opensimmer.shared.generated.resources.search_nothing_found
import opensimmer.shared.generated.resources.search_nothing_found_all_text
import opensimmer.shared.generated.resources.search_nothing_found_scope_text
import opensimmer.shared.generated.resources.search_offline
import opensimmer.shared.generated.resources.search_recent_searches
import opensimmer.shared.generated.resources.search_recently_viewed
import opensimmer.shared.generated.resources.search_see_all_of
import opensimmer.shared.generated.resources.shopping_checked
import kotlin.time.Clock

/**
 * Search over the whole window. [isNew] starts it empty with the keyboard up; coming back from a
 * result it isn't, and shows the results as they were.
 */
@Composable
fun SearchRoute(
    isNew: Boolean,
    onStarted: () -> Unit,
    onOpen: (AppNavRequest) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.collectAsState()
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isNew) {
            viewModel.onEvent(SearchIntent.Closed)
            // The field is only there once the screen has been laid out.
            withFrameNanos {}
            field.requestFocus()
            onStarted()
        }
        viewModel.onEvent(SearchIntent.Opened)
    }
    val dismiss = {
        viewModel.onEvent(SearchIntent.Closed)
        onDismiss()
    }
    BackHandler(onBack = dismiss)
    SearchScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpen = onOpen,
        onDismiss = dismiss,
        fieldFocus = field,
        // On desktop, where the field keeps the focus, Escape is the way back.
        modifier = modifier.onKeyEvent { event ->
            val leaves = event.type == KeyEventType.KeyDown && event.key == Key.Escape
            if (leaves) dismiss()
            leaves
        },
    )
}

/**
 * Recipes, shopping lists, their items and the meal plan in one search. Before typing: the last
 * searches, and the recipes last opened. Mirrors Features/Search/SearchView.swift.
 */
@Composable
internal fun SearchScreen(
    state: SearchState,
    onEvent: (SearchIntent) -> Unit,
    onOpen: (AppNavRequest) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    fieldFocus: FocusRequester = remember { FocusRequester() },
    today: LocalDate = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) {
    // Only what was opened from a search is worth remembering it for.
    val openResult: (AppNavRequest) -> Unit = { request ->
        onEvent(SearchIntent.Submitted)
        onOpen(request)
    }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp, bottom = 4.dp),
            ) {
                SearchField(
                    query = state.query,
                    onEvent = onEvent,
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .widthIn(max = CONTENT_MAX_WIDTH)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .focusRequester(fieldFocus),
                )
                if (!state.isBlank) Scopes(state.scope, onEvent)
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            ) {
                if (state.isOffline && !state.isBlank) item(key = "offline") { OfflineNote() }
                when {
                    state.isBlank -> beforeTyping(state, onEvent, onOpen)
                    state.foundNothing -> item(key = "nothing") { NothingFound(state) }
                    else -> results(state, today, onEvent, openResult)
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onEvent: (SearchIntent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    SyncedTextField(
        value = query,
        onValueChange = { onEvent(SearchIntent.QueryChanged(it)) },
        placeholder = { Text(stringResource(Res.string.search_field), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            IconButton(onClick = onDismiss) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.common_back))
            }
        },
        trailingIcon = if (query.isEmpty()) null else {
            {
                IconButton(onClick = { onEvent(SearchIntent.QueryChanged("")) }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.common_clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = {
            onEvent(SearchIntent.Submitted)
            keyboard?.hide()
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier,
    )
}

@Composable
private fun Scopes(selected: SearchScope, onEvent: (SearchIntent) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .widthIn(max = CONTENT_MAX_WIDTH)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        SearchScope.entries.forEach { scope ->
            SelectableChip(
                label = scope.label(),
                selected = scope == selected,
                onClick = { onEvent(SearchIntent.ScopeSelected(scope)) },
            )
        }
    }
}

@Composable
private fun SearchScope.label(): String = stringResource(
    when (this) {
        SearchScope.All -> Res.string.search_all
        SearchScope.Recipes -> Res.string.recipes
        SearchScope.Lists -> Res.string.search_lists
        SearchScope.Items -> Res.string.search_items
        SearchScope.MealPlan -> Res.string.search_meal_plan
    }
)

private fun LazyListScope.beforeTyping(
    state: SearchState,
    onEvent: (SearchIntent) -> Unit,
    onOpen: (AppNavRequest) -> Unit,
) {
    if (state.recentQueries.isNotEmpty()) {
        item(key = "recent-queries") { Header(stringResource(Res.string.search_recent_searches)) }
        items(state.recentQueries, key = { "query-$it" }) { query ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onEvent(SearchIntent.QueryChanged(query)) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(query, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (state.recentRecipes.isNotEmpty()) {
        item(key = "recent-recipes") {
            Header(stringResource(Res.string.search_recently_viewed))
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.recentRecipes, key = { it.id }) { recipe ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .width(132.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button) { onOpen(AppNavRequest.OpenRecipe(recipe.id)) },
                    ) {
                        Photo(recipe, Modifier.size(132.dp).clip(MaterialTheme.shapes.medium))
                        Text(
                            recipe.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.results(
    state: SearchState,
    today: LocalDate,
    onEvent: (SearchIntent) -> Unit,
    onOpen: (AppNavRequest) -> Unit,
) {
    group(SearchScope.Recipes, state.shownRecipes, state.recipes.size, { it.id }, onEvent) { recipe ->
        ResultRow(recipe.name, recipe.totalTime.orEmpty(), state.query, { onOpen(AppNavRequest.OpenRecipe(recipe.id)) }) {
            Photo(recipe, Modifier.size(48.dp).clip(MaterialTheme.shapes.small))
        }
    }
    group(SearchScope.Lists, state.shownLists, state.lists.size, { it.id }, onEvent) { list ->
        ResultRow(list.name, list.line(), state.query, { onOpen(AppNavRequest.OpenShoppingList(list.id)) }) {
            ResultIcon(Icons.Rounded.ShoppingCart)
        }
    }
    group(SearchScope.Items, state.shownItems, state.items.size, { it.id }, onEvent) { item ->
        ResultRow(
            name = if (item.quantity.isEmpty()) item.name else "${item.quantity} ${item.name}",
            line = if (item.checked) stringResource(Res.string.search_item_checked, item.listName) else item.listName,
            query = state.query,
            onClick = { onOpen(AppNavRequest.OpenShoppingList(item.listId, item.id)) },
        ) {
            ResultIcon(if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank)
        }
    }
    group(SearchScope.MealPlan, state.shownPlans, state.plans.size, { it.id.toString() }, onEvent) { plan ->
        ResultRow(plan.title, plan.line(today), state.query, { onOpen(AppNavRequest.OpenMealPlan(plan.date)) }) {
            ResultIcon(Icons.Rounded.CalendarMonth)
        }
    }
    if (state.isSearching) item(key = "searching") {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp))
        }
    }
}

/** One kind of result, with "See all" when there are more than are [shown]. */
private fun <T> LazyListScope.group(
    scope: SearchScope,
    shown: List<T>,
    total: Int,
    id: (T) -> String,
    onEvent: (SearchIntent) -> Unit,
    row: @Composable (T) -> Unit,
) {
    if (shown.isEmpty()) return
    item(key = "header-$scope") {
        Header(
            title = scope.label(),
            onSeeAll = if (total > shown.size) ({ onEvent(SearchIntent.ScopeSelected(scope)) }) else null,
        )
    }
    items(shown, key = { "$scope-${id(it)}" }) { row(it) }
}

@Composable
private fun Header(title: String, onSeeAll: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp).heightIn(min = 48.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onSeeAll != null) {
            val label = stringResource(Res.string.search_see_all_of, title)
            TextButton(onClick = onSeeAll, modifier = Modifier.semantics { contentDescription = label }) {
                Text(stringResource(Res.string.cookbooks_see_all))
            }
        }
    }
}

@Composable
private fun ResultRow(
    name: String,
    line: String,
    query: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        leading()
        Column {
            Text(
                matched(name, query),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (line.isNotEmpty()) Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The name with what was typed in bold. */
private fun matched(name: String, query: String): AnnotatedString = buildAnnotatedString {
    val term = query.trim()
    val start = if (term.isEmpty()) -1 else name.indexOf(term, ignoreCase = true)
    if (start < 0) {
        append(name)
    } else {
        append(name.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name.substring(start, start + term.length)) }
        append(name.substring(start + term.length))
    }
}

@Composable
private fun Photo(recipe: RecipeSummary, modifier: Modifier) {
    AsyncImage(
        model = recipe.image,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer),
    )
}

@Composable
private fun ResultIcon(icon: ImageVector) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OfflineNote() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(Res.string.search_offline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NothingFound(state: SearchState) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        Text(
            stringResource(Res.string.search_nothing_found, state.query.trim()),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(
                if (state.scope == SearchScope.All) Res.string.search_nothing_found_all_text
                else Res.string.search_nothing_found_scope_text
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ListResult.line(): String {
    val items = pluralStringResource(Res.plurals.common_items, itemCount, itemCount)
    return if (checkedCount == 0) items else "$items · ${stringResource(Res.string.shopping_checked, checkedCount)}"
}

/** "Today · Dinner", "Thursday, Dec 31 · Dinner" or "Dec 28 – Jan 3 · Dinner". */
@Composable
private fun PlanResult.line(today: LocalDate): String {
    val day = when {
        isWholeWeek -> weekRangeLabel(date, date.plus(6, DateTimeUnit.DAY))
        date == today -> stringResource(Res.string.common_today)
        else -> date.dayTitle()
    }
    return "$day · ${type.label()}"
}

/** Keeps the results readable across a wide window. */
private val CONTENT_MAX_WIDTH = 720.dp

@Preview
@Composable
private fun SearchResultsPreview() = SearchPreview(
    SearchState(
        query = "lem",
        recipes = listOf(previewRecipe("Lemon ricotta pancakes"), previewRecipe("Lemon chicken")),
        lists = listOf(ListResult("list", "Lemonade stand", itemCount = 6, checkedCount = 2)),
        items = listOf(ItemResult("item", "costco", "Costco run", "4", "lemons", checked = false)),
        plans = listOf(PlanResult(1, LocalDate(2026, 12, 31), isWholeWeek = false, type = MealType.Dinner, title = "Lemon chicken")),
    )
)

@Preview
@Composable
private fun SearchBeforeTypingPreview() = SearchPreview(
    SearchState(
        recentQueries = listOf("salmon", "lemon"),
        recentRecipes = listOf(previewRecipe("Miso salmon"), previewRecipe("Shakshuka")),
    )
)

@Preview
@Composable
private fun SearchNothingFoundPreview() = SearchPreview(SearchState(query = "xyz", isOffline = true))

@Composable
private fun SearchPreview(state: SearchState) = OpenSimmerTheme {
    SearchScreen(state = state, onEvent = {}, onOpen = {}, onDismiss = {}, today = LocalDate(2026, 12, 30))
}

private fun previewRecipe(name: String) = RecipeSummary(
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
