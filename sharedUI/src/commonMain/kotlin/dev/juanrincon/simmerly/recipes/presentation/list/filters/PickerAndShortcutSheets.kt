package dev.juanrincon.simmerly.recipes.presentation.list.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.recipes.domain.query.Organizer
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup
import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcut
import dev.juanrincon.simmerly.recipes.domain.query.ShortcutKeys
import dev.juanrincon.simmerly.recipes.domain.query.get
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState

@Composable
private fun BackOrClose(back: Boolean, onClick: () -> Unit, backLabel: String) {
    IconButton(onClick = onClick) {
        if (back) Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backLabel)
        else Icon(Icons.Rounded.Close, contentDescription = "Close")
    }
}

// region Picker

/**
 * A full-height list of one group's organizers to tick. Ingredients are searched on the server;
 * the rest come from this device. [fromFilters] puts a back arrow to the Filters sheet in place
 * of the close button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrganizerPickerSheet(
    group: OrganizerGroup,
    fromFilters: Boolean,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
    recordUse: Boolean = true,
) {
    ModalBottomSheet(
        onDismissRequest = onBack,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxHeight(0.92f).navigationBarsPadding()) {
            OrganizerPickerBody(
                group = group,
                back = fromFilters,
                state = state,
                onEvent = onEvent,
                onBack = onBack,
                recordUse = recordUse,
                modifier = Modifier.weight(1f),
            )
            ShowRecipesButton(
                count = state.resultCount.takeIf { !state.filters.isEmpty } ?: state.libraryCount,
                onClick = onDone,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * The picker without its sheet: header, search, Any/All, and the rows. The foldable and desktop
 * library show it in their side pane, where the list beside it updates as rows are ticked.
 */
@Composable
internal fun OrganizerPickerBody(
    group: OrganizerGroup,
    back: Boolean,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    /** Whether ticks count toward learning shortcuts; not while editing a cookbook. */
    recordUse: Boolean = true,
) {
    val isFoods = group == OrganizerGroup.Foods
    var localQuery by rememberSaveable(group) { mutableStateOf("") }
    val query = if (isFoods) state.foodSearch.query else localQuery
    LaunchedEffect(group) { if (isFoods) onEvent(RecipeListIntent.OnFoodSearchChanged("")) }

    val filter = state.filters[group]
    val rows: List<Organizer> = remember(group, state.organizers, state.foodSearch, state.foodNames, filter.ids, localQuery) {
        val selected = filter.ids.map { Organizer(it, state.organizer(group, it)) }.sortedBy { it.name.lowercase() }
        val candidates = if (isFoods) state.foodSearch.results
        else state.organizers[group].orEmpty().filter { localQuery.isBlank() || it.name.contains(localQuery.trim(), ignoreCase = true) }
        val matchingSelected = if (query.isBlank()) selected else selected.filter { it.name.contains(query.trim(), ignoreCase = true) }
        matchingSelected + candidates.filterNot { it.id in filter.ids }
    }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = back, onClick = onBack, backLabel = "Back to filters")
            Text(FilterText.groupTitle(group), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (filter.isActive) TextButton(onClick = { onEvent(RecipeListIntent.OnGroupCleared(group)) }) { Text("Clear") }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { if (isFoods) onEvent(RecipeListIntent.OnFoodSearchChanged(it)) else localQuery = it },
            placeholder = { Text("Search ${FilterText.groupTitle(group).lowercase()}") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        )
        FilterText.pickerHint(group)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            listOf(false, true).forEachIndexed { index, all ->
                SegmentedButton(
                    selected = filter.matchAll == all,
                    onClick = { onEvent(RecipeListIntent.OnMatchAllChanged(group, all)) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) { Text(if (all) "All of these" else "Any of these") }
            }
        }
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
            if (isFoods && state.foodSearch.isLoading && rows.isEmpty()) {
                item { Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() } }
            }
            items(rows, key = { it.id }) { organizer ->
                val on = organizer.id in filter.ids
                ListItem(
                    checked = on,
                    onCheckedChange = { onEvent(RecipeListIntent.OnOrganizerToggled(group, organizer, fromSheet = recordUse)) },
                    leadingContent = { Checkbox(checked = on, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = containerColor),
                ) {
                    Text(organizer.name)
                }
            }
            if (rows.isEmpty() && !(isFoods && state.foodSearch.isLoading)) {
                item {
                    val text = when {
                        isFoods && state.foodSearch.failed -> "Couldn’t reach your server. Try again when you’re back online."
                        query.isNotBlank() -> "No ${FilterText.groupTitle(group).lowercase()} match “${query.trim()}”."
                        else -> "No ${FilterText.groupTitle(group).lowercase()} yet."
                    }
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

// endregion

// region Save as cookbook

@Composable
internal fun SaveCookbookSheet(state: RecipeListState, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    FilterSheet(
        onDismiss = onDismiss,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryAction("Cancel", onDismiss, Modifier.weight(1f))
                Button(
                    onClick = { onSave(name) },
                    enabled = name.isNotBlank() && !state.isSavingCookbook,
                    modifier = Modifier.weight(1f),
                ) { Text("Save") }
            }
        },
    ) {
        SheetTitle("Save as a cookbook")
        SaveCookbookFields(state, name, onNameChange = { name = it }, modifier = Modifier.padding(horizontal = 24.dp))
    }
}

/** The name field and what the new cookbook will show, for the sheet and the dialog alike. */
@Composable
internal fun SaveCookbookFields(
    state: RecipeListState,
    name: String,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            "It fills itself: new recipes that match show up on their own.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Shows", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(FilterText.summary(state.filters, state), style = MaterialTheme.typography.bodyLarge)
            Text(
                "${state.resultCount ?: "…"} recipes today. Everyone in your household sees it under Cookbooks. Sort order isn’t saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// endregion

// region Shortcuts

/** Long-pressing a shortcut: why it's there, and pin, remove or edit them all. */
@Composable
internal fun ShortcutMenuSheet(
    shortcut: RecipeShortcut,
    autoUpdate: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onEditAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    FilterSheet(onDismiss = onDismiss) {
        SheetTitle(FilterText.shortcut(shortcut))
        Text(
            shortcutWhy(shortcut, autoUpdate),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        MenuRow(if (shortcut.pinned) "Unpin" else "Pin so it always stays", if (shortcut.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin) {
            onEvent(RecipeListIntent.OnShortcutPinToggled(shortcut.key, fromMenu = true))
            onDismiss()
        }
        MenuRow("Remove from shortcuts", Icons.Rounded.RemoveCircleOutline) {
            onEvent(RecipeListIntent.OnShortcutRemoved(shortcut.key, fromMenu = true))
            onDismiss()
        }
        MenuRow("Edit all shortcuts", Icons.Rounded.Tune, onEditAll)
        Spacer(Modifier.size(8.dp))
    }
}

/** Why a shortcut is in the row, under its name in the menu. */
internal fun shortcutWhy(shortcut: RecipeShortcut, autoUpdate: Boolean): String {
    if (shortcut.pinned) return "Pinned, so it stays in your row."
    val origin = if (shortcut.isStarter) "A starter shortcut." else "Added because you pick it often."
    return if (autoUpdate) "$origin It goes away if you don’t use it for a month." else origin
}

/** One of the shortcuts the row starts with, rather than one learned from use. */
internal val RecipeShortcut.isStarter: Boolean get() = ShortcutKeys.defaults.any { it.key == key }

@Composable
private fun MenuRow(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Text(text)
    }
}

/** Shortcuts: the row in order, pin or remove each, add the built-in ones, and the auto switch. */
@Composable
internal fun ShortcutsSheet(
    state: RecipeListState,
    fromFilters: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    FilterSheet(
        onDismiss = onDismiss,
        footer = { ShortcutsFooter(onEvent, onDone = onDismiss) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = fromFilters, onClick = onBack, backLabel = "Back to filters")
            Text("Shortcuts", style = MaterialTheme.typography.titleLarge)
        }
        ShortcutsList(state, onEvent)
    }
}

/** Shortcuts without their sheet, for the library's side pane. */
@Composable
internal fun ShortcutsPane(
    state: RecipeListState,
    back: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = back, onClick = onBack, backLabel = "Back to filters")
            Text("Shortcuts", style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ShortcutsList(state, onEvent, containerColor)
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            ShortcutsFooter(onEvent, onDone = onBack)
        }
    }
}

@Composable
private fun ShortcutsFooter(onEvent: (RecipeListIntent) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = { onEvent(RecipeListIntent.OnShortcutsReset) }) { Text("Reset to defaults") }
        Spacer(Modifier.weight(1f))
        Button(onClick = onDone) { Text("Done") }
    }
}

@Composable
private fun ShortcutsList(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val settings = state.shortcuts
    Text(
        "The chips next to Sort. Simmerly adds filters you keep using and drops ones you stop tapping. Pin one to keep it no matter what.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    Text(
        "In your row · ${settings.shortcuts.size} of ${ShortcutKeys.MAX}",
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    settings.shortcuts.forEach { shortcut ->
        val label = FilterText.shortcut(shortcut)
        ListItem(
            supportingContent = {
                Text(
                    when {
                        shortcut.pinned -> "Pinned"
                        shortcut.isStarter -> "Starter shortcut"
                        else -> "Learned from your picks"
                    },
                    color = if (shortcut.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingContent = { Icon(shortcutIcon(shortcut.key), contentDescription = null) },
            trailingContent = {
                Row {
                    IconToggleButton(
                        checked = shortcut.pinned,
                        onCheckedChange = { onEvent(RecipeListIntent.OnShortcutPinToggled(shortcut.key, fromMenu = false)) },
                    ) {
                        Icon(
                            if (shortcut.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin $label",
                        )
                    }
                    IconButton(onClick = { onEvent(RecipeListIntent.OnShortcutRemoved(shortcut.key, fromMenu = false)) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove $label")
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = containerColor),
        ) {
            Text(label)
        }
    }
    // Until Simmerly learns from use, the built-in shortcuts that aren't in the row can be added back.
    val missing = BUILT_IN.filter { key -> settings.shortcuts.none { it.key == key } }
    if (missing.isNotEmpty()) {
        Text(
            "Add a shortcut",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
        )
        missing.forEach { key ->
            val shortcut = RecipeShortcut(key, pinned = true)
            val label = FilterText.shortcut(shortcut)
            ListItem(
                leadingContent = { Icon(shortcutIcon(key), contentDescription = null) },
                trailingContent = {
                    IconButton(
                        onClick = { onEvent(RecipeListIntent.OnShortcutRestored(settings.shortcuts.size, shortcut)) },
                        enabled = !settings.isFull,
                    ) { Icon(Icons.Rounded.AddCircle, contentDescription = "Add $label") }
                },
                colors = ListItemDefaults.colors(containerColor = containerColor),
            ) {
                Text(label)
            }
        }
        if (settings.isFull) {
            Text(
                "Your row is full. Remove one to add another.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .toggleable(value = settings.autoUpdate, role = Role.Switch) { onEvent(RecipeListIntent.OnAutoShortcutsToggled) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Update shortcuts on their own", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (settings.autoUpdate) "Adds a filter after you pick it on 3 different days. Drops unpinned ones after a month unused."
                else "Off. Your row only changes when you change it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = settings.autoUpdate, onCheckedChange = null)
    }
}

private val BUILT_IN = listOf(ShortcutKeys.FAVORITES, ShortcutKeys.QUICK, ShortcutKeys.NOT_LATELY, ShortcutKeys.TOP_RATED)

// endregion
