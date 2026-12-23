package dev.juanrincon.simmerly.recipes.presentation.details

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.juanrincon.simmerly.core.presentation.KeepScreenOnWhileCooking
import dev.juanrincon.simmerly.core.presentation.shortDayLabel
import dev.juanrincon.simmerly.mealplan.presentation.RecipeMealPlanSheet
import dev.juanrincon.simmerly.mealplan.presentation.labelRes
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.core.presentation.asStringSuspend
import dev.juanrincon.simmerly.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.simmerly.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.simmerly.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.simmerly.recipes.presentation.print.PrintShortcut
import dev.juanrincon.simmerly.recipes.presentation.print.RecipePrint
import dev.juanrincon.simmerly.recipes.presentation.share.RecipeShareModal
import dev.juanrincon.simmerly.recipes.presentation.details.orbit.RecipeDetailsSideEffect
import dev.juanrincon.simmerly.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.simmerly.recipes.presentation.details.orbit.RecipeMode
import dev.juanrincon.simmerly.recipes.presentation.imports.DeleteImportDialog
import dev.juanrincon.simmerly.recipes.presentation.imports.QuickLook
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import org.jetbrains.compose.resources.getString
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_cancel
import simmerly.shared.generated.resources.common_delete
import simmerly.shared.generated.resources.common_view_list
import simmerly.shared.generated.resources.recipe_added_to_meal_any_day
import simmerly.shared.generated.resources.recipe_added_to_meal_on_day
import simmerly.shared.generated.resources.recipe_delete
import simmerly.shared.generated.resources.recipe_made_undo
import simmerly.shared.generated.resources.recipe_copy_made
import simmerly.shared.generated.resources.recipe_copy_edit
import simmerly.shared.generated.resources.recipe_the_recipe_will_be_removed_for
import simmerly.shared.generated.resources.recipe_this_recipe_is_locked_only_the
import simmerly.shared.generated.resources.recipe_view_plan

@Composable
fun RecipeDetailsRoute(
    recipeId: String,
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {},
    onToggleComments: (recipeId: String) -> Unit,
    commentsOpen: Boolean = false,
    onStartCooking: (recipeId: String) -> Unit = {},
    onNavigateToShoppingList: (listId: String) -> Unit = {},
    onOpenTimeline: (recipeId: String) -> Unit = {},
    onEditRecipe: (recipeId: String) -> Unit = {},
    /** Shows the "Give it a quick look" card until it's dismissed. */
    justImported: Boolean = false,
    /** A copy that was just made: says so, with a shortcut to edit it. */
    justDuplicated: Boolean = false,
    onOpenCopy: (recipeId: String) -> Unit = {},
    onMatchIngredients: (recipeId: String) -> Unit = {},
    onOpenMealPlan: (date: kotlinx.datetime.LocalDate) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    viewModel: RecipeDetailsViewModel = koinViewModel { parametersOf(recipeId) }
) {
    val state by viewModel.collectAsState()
    KeepScreenOnWhileCooking()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    viewModel.collectSideEffect { effect ->
        when (effect) {
            // Snackbars run on their own: waiting for one here would hold up whatever comes next.
            is RecipeDetailsSideEffect.ShowMessage -> scope.launch {
                snackbarHostState.showSnackbar(effect.message.asStringSuspend())
            }

            RecipeDetailsSideEffect.RecipeDeleted -> onNavigateBack()

            is RecipeDetailsSideEffect.RecipeDuplicated -> onOpenCopy(effect.recipeId)

            is RecipeDetailsSideEffect.MarkedMade -> scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = effect.message.asStringSuspend(),
                    actionLabel = getString(Res.string.recipe_made_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.onEvent(RecipeDetailsIntent.UndoMadeToday(effect.made))
                }
            }

            is RecipeDetailsSideEffect.ItemsAdded -> scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = effect.message.asStringSuspend(),
                    actionLabel = getString(Res.string.common_view_list),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) onNavigateToShoppingList(effect.listId)
            }
        }
    }
    var copyMessageShown by rememberSaveable(recipeId) { mutableStateOf(!justDuplicated) }
    LaunchedEffect(recipeId, state.loading) {
        if (copyMessageShown || state.loading) return@LaunchedEffect
        copyMessageShown = true
        val result = snackbarHostState.showSnackbar(
            message = getString(Res.string.recipe_copy_made),
            actionLabel = getString(Res.string.recipe_copy_edit),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) onEditRecipe(recipeId)
    }
    var quickLookOpen by rememberSaveable(recipeId) { mutableStateOf(justImported) }
    val uriHandler = LocalUriHandler.current
    val quickLook = if (quickLookOpen && !state.loading) QuickLook(
        onMatch = if (state.recipe.ingredients.any { it.isPlainText }) ({ onMatchIngredients(recipeId) }) else null,
        someMatched = state.recipe.isParsed,
        onSeeOriginal = state.recipe.link?.let { link ->
            { runCatching { uriHandler.openUri(link) }.getOrDefault(Unit) }
        },
        onEdit = { onEditRecipe(recipeId) },
        onDelete = { viewModel.onEvent(RecipeDetailsIntent.RequestDelete) },
        onDismiss = { quickLookOpen = false },
    ) else null
    var shareOpen by rememberSaveable { mutableStateOf(false) }
    // A restored screen can have this open before the recipe is back.
    if (shareOpen && state.recipe.id.isNotEmpty()) RecipeShareModal(state.recipe, onDismiss = { shareOpen = false })
    var printOpen by rememberSaveable { mutableStateOf(false) }
    RecipePrint(
        recipe = state.recipe,
        // A restored screen can have this open before the recipe is back.
        open = printOpen && state.recipe.id.isNotEmpty(),
        onClose = { printOpen = false },
        onMessage = { scope.launch { snackbarHostState.showSnackbar(it) } },
    )
    PrintShortcut(enabled = !state.loading && !printOpen && !shareOpen && state.duplicate == null) { printOpen = true }
    var mealPlanSheetOpen by remember { mutableStateOf(false) }
    if (mealPlanSheetOpen) {
        RecipeMealPlanSheet(
            recipeId = recipeId,
            onDismiss = { mealPlanSheetOpen = false },
            onAdded = { entry ->
                mealPlanSheetOpen = false
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = getString(entry.type.labelRes).lowercase().let { meal ->
                            if (entry.isWholeWeek) getString(Res.string.recipe_added_to_meal_any_day, meal)
                            else getString(Res.string.recipe_added_to_meal_on_day, meal, entry.date.shortDayLabel())
                        },
                        actionLabel = getString(Res.string.recipe_view_plan),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) onOpenMealPlan(entry.date)
                }
            },
        )
    }
    RecipeDetailsScreen(
        state = state,
        quickLook = quickLook,
        onAddToMealPlan = { mealPlanSheetOpen = true },
        onShare = { shareOpen = true },
        onPrint = { printOpen = true },
        // The comments pane and the settings sheet both take a share of the window, so opening one
        // closes the other.
        onEvent = { event ->
            if (event is RecipeDetailsIntent.ShowSettings && commentsOpen) onToggleComments(recipeId)
            viewModel.onEvent(event)
        },
        onNavigateBack = onNavigateBack,
        onToggleComments = { id ->
            if (!commentsOpen && state.showSettings) viewModel.onEvent(RecipeDetailsIntent.DismissSettings)
            onToggleComments(id)
        },
        commentsOpen = commentsOpen,
        onStartCooking = onStartCooking,
        onOpenTimeline = onOpenTimeline,
        onEdit = { id ->
            if (state.editLocked) {
                scope.launch {
                    snackbarHostState.showSnackbar(getString(Res.string.recipe_this_recipe_is_locked_only_the))
                }
            } else {
                onEditRecipe(id)
            }
        },
        sharedTransitionScope = sharedTransitionScope,
        snackbarHostState = snackbarHostState,
        modifier = modifier
    )
}

@Composable
internal fun RecipeDetailsScreen(
    state: RecipeDetailsState,
    quickLook: QuickLook?,
    onEvent: (RecipeDetailsIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleComments: (recipeId: String) -> Unit,
    commentsOpen: Boolean,
    onStartCooking: (recipeId: String) -> Unit,
    onOpenTimeline: (recipeId: String) -> Unit,
    onEdit: (recipeId: String) -> Unit,
    onAddToMealPlan: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null
) {
    if (state.showDeleteConfirm && quickLook != null) {
        DeleteImportDialog(
            onConfirm = { onEvent(RecipeDetailsIntent.ConfirmDelete) },
            onDismiss = { onEvent(RecipeDetailsIntent.DismissDelete) },
        )
    } else if (state.showDeleteConfirm) {
        ConfirmDeleteRecipeDialog(
            title = state.recipe.title.asString(),
            onConfirm = { onEvent(RecipeDetailsIntent.ConfirmDelete) },
            onDismiss = { onEvent(RecipeDetailsIntent.DismissDelete) },
        )
    }

    state.duplicate?.let { DuplicateRecipeDialog(it, onEvent) }

    state.addToList?.let { sheet ->
        // Desktop gets the single-step dialog from the Simmerly Desktop design; narrower windows
        // keep the phone's three-step sheet.
        if (isTwoPaneWidth()) {
            AddToListDialog(
                sheet = sheet,
                recipeTitle = state.recipe.title.asString(),
                ingredients = state.recipe.ingredients,
                onEvent = onEvent,
            )
        } else {
            AddToListSheet(
                sheet = sheet,
                recipeTitle = state.recipe.title.asString(),
                ingredients = state.recipe.ingredients,
                onEvent = onEvent,
            )
        }
    }

    // Phones get a modal side sheet; foldable and desktop widths dock a standard one beside the
    // recipe (below, around the content).
    val sideBySide = isMediumWidthOrWider()
    if (state.showSettings && !sideBySide) {
        ModalSettingsSideSheet(
            settings = state.recipe.settings,
            onSettingChanged = { onEvent(RecipeDetailsIntent.UpdateSettings(it)) },
            onDismiss = { onEvent(RecipeDetailsIntent.DismissSettings) },
        )
    }

    val isExpanded = isTwoPaneWidth()
    // A docked settings sheet or the comments pane narrows the recipe to about phone width.
    val narrow = (state.showSettings && sideBySide) || commentsOpen

    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            AnimatedContent(state.mode) { mode ->
                when (mode) {
                    RecipeMode.READ_ONLY -> {
                        AnimatedContent(isExpanded) { expanded ->
                            if (expanded) {
                                ExpandedView(
                                    state = state,
                                    quickLook = quickLook,
                                    onEvent = onEvent,
                                    onToggleComments = onToggleComments,
                                    commentsOpen = commentsOpen,
                                    narrow = narrow,
                                    onStartCooking = onStartCooking,
                                    onOpenTimeline = onOpenTimeline,
                                    onEdit = onEdit,
                                    onAddToMealPlan = { onAddToMealPlan() },
                                    onShare = onShare,
                                    onPrint = onPrint,
                                    modifier = modifier,
                                )
                            } else {
                                CompactRecipeDetails(
                                    state = state,
                                    quickLook = quickLook,
                                    onEvent = onEvent,
                                    onNavigateBack = onNavigateBack,
                                    onToggleComments = onToggleComments,
                                    onStartCooking = onStartCooking,
                                    onOpenTimeline = onOpenTimeline,
                                    onEdit = onEdit,
                                    onAddToMealPlan = { onAddToMealPlan() },
                                    onShare = onShare,
                                    onPrint = onPrint,
                                    commentsOpen = commentsOpen,
                                narrow = narrow,
                                    sharedTransitionScope = sharedTransitionScope,
                                    modifier = modifier,
                                    snackbarHostState = snackbarHostState,
                                )
                            }
                        }
                    }

                    RecipeMode.EDIT -> TODO()
                }
            }
            if (isMediumWidthOrWider()) {
                WideSnackbarHost(snackbarHostState, narrow = narrow, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        StandardSettingsSideSheet(
            visible = state.showSettings && sideBySide,
            settings = state.recipe.settings,
            onSettingChanged = { onEvent(RecipeDetailsIntent.UpdateSettings(it)) },
            onClose = { onEvent(RecipeDetailsIntent.DismissSettings) },
        )
    }
}

@Composable
private fun ConfirmDeleteRecipeDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.recipe_delete, title)) },
        text = { Text(stringResource(Res.string.recipe_the_recipe_will_be_removed_for)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}
