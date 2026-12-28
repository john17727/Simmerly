package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.edit_add_ingredients_first
import opensimmer.shared.generated.resources.edit_edit_recipe
import opensimmer.shared.generated.resources.edit_ingredients_in_step
import opensimmer.shared.generated.resources.edit_needs_attention
import opensimmer.shared.generated.resources.edit_plain_text_count
import opensimmer.shared.generated.resources.edit_saved_on_this_device
import opensimmer.shared.generated.resources.edit_saving
import opensimmer.shared.generated.resources.edit_tab_cook
import opensimmer.shared.generated.resources.edit_tab_details
import opensimmer.shared.generated.resources.edit_tab_more_wide
import opensimmer.shared.generated.resources.edit_tick_what_this_step_uses_cook
import opensimmer.shared.generated.resources.edit_unsaved_changes
import opensimmer.shared.generated.resources.edit_untitled_recipe

/** The foldable's three tabs; the desktop shows the last two, with Details always beside them. */
internal enum class WideEditTab(val label: StringResource) {
    Details(Res.string.edit_tab_details),
    Cook(Res.string.edit_tab_cook),
    More(Res.string.edit_tab_more_wide),
}

/** Close, the title with the recipe's name under it, and Save with "Unsaved changes" beside it. */
@Composable
internal fun WideEditTopBar(state: RecipeEditState, onClose: () -> Unit, onSave: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_close)) }
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.edit_edit_recipe), style = MaterialTheme.typography.titleLarge)
            Text(
                state.draft.name.trim().ifEmpty { stringResource(Res.string.edit_untitled_recipe) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.isDirty) {
            Text(
                if (state.isOffline) stringResource(Res.string.edit_saved_on_this_device) else stringResource(Res.string.edit_unsaved_changes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = onSave, enabled = state.canSave) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(stringResource(Res.string.edit_saving), Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(Res.string.common_save))
            }
        }
    }
}

@Composable
internal fun WideEditTabs(
    tabs: List<WideEditTab>,
    selected: WideEditTab,
    state: RecipeEditState,
    onSelect: (WideEditTab) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = tabs.indexOf(selected).coerceAtLeast(0)) {
        tabs.forEach { tab ->
            val [badge, description] = when (tab) {
                WideEditTab.Details -> (if (state.nameMissing) "!" else null) to stringResource(Res.string.edit_needs_attention)
                WideEditTab.Cook -> state.draft.plainTextCount.takeIf { it > 0 }?.toString().let { it to stringResource(Res.string.edit_plain_text_count, it.orEmpty()) }
                WideEditTab.More -> null to ""
            }
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    if (badge == null) Text(stringResource(tab.label))
                    else BadgedBox(badge = {
                        Badge(Modifier.semantics { contentDescription = description }) { Text(badge) }
                    }) { Text(stringResource(tab.label), Modifier.padding(end = 6.dp)) }
                },
            )
        }
    }
}

/**
 * Ingredients beside the steps, each scrolling on its own, so a step can be written while reading
 * the list. With a step selected the ingredient column becomes that step's checklist.
 */
@Composable
internal fun IngredientsAndSteps(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    selectedStep: String?,
    onSelectStep: (String?) -> Unit,
    ingredientsWidth: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        // The design's column width, held to half the room on a narrow unfolded phone.
        val columnWidth = min(ingredientsWidth, maxWidth / 2)
        Row(Modifier.fillMaxSize()) {
            val steps = state.draft.steps
            val index = steps.indexOfFirst { it.key == selectedStep }
            if (index >= 0) {
                StepIngredientsPanel(state, index, onEvent, onDone = { onSelectStep(null) }, Modifier.width(columnWidth).fillMaxHeight())
            } else {
                EditIngredientsTab(state, onEvent, onOpenSheet, Modifier.width(columnWidth).fillMaxHeight(), titled = true)
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            EditStepsTab(
                state, onEvent, onOpenSheet,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                selectedKey = selectedStep,
                onSelect = onSelectStep,
            )
        }
    }
}

/** The selected step's ingredients, ticked when the step uses them. Replaces the phone's link sheet. */
@Composable
private fun StepIngredientsPanel(
    state: RecipeEditState,
    index: Int,
    onEvent: (RecipeEditIntent) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = state.draft.steps[index]
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.edit_ingredients_in_step, index + 1), style = MaterialTheme.typography.titleLarge)
                Hint(stringResource(Res.string.edit_tick_what_this_step_uses_cook))
            }
            TextButton(onClick = onDone) { Text(stringResource(Res.string.common_done)) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            if (state.draft.items.isEmpty()) Hint(stringResource(Res.string.edit_add_ingredients_first), Modifier.padding(16.dp))
            StepLinkChecklist(state, step, onEvent)
        }
    }
}

/** The foldable: the rail stays beside it, and the parts sit under three tabs. */
@Composable
internal fun FoldEditBody(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    tab: WideEditTab,
    onTab: (WideEditTab) -> Unit,
    selectedStep: String?,
    onSelectStep: (String?) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        WideEditTabs(WideEditTab.entries, tab, state, onTab)
        when (tab) {
            WideEditTab.Details -> EditDetailsColumns(state, onEvent, onOpenSheet, Modifier.weight(1f))
            WideEditTab.Cook -> IngredientsAndSteps(
                state, onEvent, onOpenSheet, selectedStep, onSelectStep,
                ingredientsWidth = 432.dp,
                modifier = Modifier.weight(1f),
            )
            WideEditTab.More -> EditMoreTab(state, onEvent, Modifier.weight(1f), columns = true)
        }
    }
}

/**
 * The desktop: details always on screen in a left column, where the recipe card sits on the recipe
 * page, so a missing name shows right there; the rest under two tabs on the right.
 */
@Composable
internal fun DeskEditBody(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    tab: WideEditTab,
    onTab: (WideEditTab) -> Unit,
    selectedStep: String?,
    onSelectStep: (String?) -> Unit,
) {
    val rightTab = if (tab == WideEditTab.Details) WideEditTab.Cook else tab
    Row(Modifier.fillMaxSize()) {
        EditDetailsAside(state, onEvent, onOpenSheet, Modifier.width(380.dp).fillMaxHeight())
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.weight(1f).fillMaxHeight()) {
            WideEditTabs(listOf(WideEditTab.Cook, WideEditTab.More), rightTab, state, onTab)
            when (rightTab) {
                WideEditTab.More -> EditMoreTab(state, onEvent, Modifier.weight(1f), columns = true)
                else -> IngredientsAndSteps(
                    state, onEvent, onOpenSheet, selectedStep, onSelectStep,
                    ingredientsWidth = 380.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
