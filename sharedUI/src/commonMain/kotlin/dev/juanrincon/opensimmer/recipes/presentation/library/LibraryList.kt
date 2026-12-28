package dev.juanrincon.opensimmer.recipes.presentation.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookCover
import dev.juanrincon.opensimmer.cookbooks.presentation.meta
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksState
import dev.juanrincon.opensimmer.cookbooks.presentation.recipeCount
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.library_all_recipes
import opensimmer.shared.generated.resources.library_cookbooks
import opensimmer.shared.generated.resources.library_move_down
import opensimmer.shared.generated.resources.library_move_up
import opensimmer.shared.generated.resources.library_new
import opensimmer.shared.generated.resources.library_new_cookbook
import opensimmer.shared.generated.resources.library_none_yet_pick_filters_then_save
import opensimmer.shared.generated.resources.library_other_households
import opensimmer.shared.generated.resources.library_public
import opensimmer.shared.generated.resources.library_reorder_cookbooks
import opensimmer.shared.generated.resources.library_use_the_arrows_everyone_in_your
import opensimmer.shared.generated.resources.library_your_household

/**
 * The library list: All recipes, then the household's cookbooks and other households'. It takes
 * the place of the phone's shelf and All cookbooks screen. Reordering happens here, with arrows.
 */
@Composable
internal fun LibraryList(
    cookbooks: CookbooksState,
    selection: String?,
    libraryCount: Int?,
    onSelect: (cookbookId: String?) -> Unit,
    onEvent: (CookbooksIntent) -> Unit,
    onNewCookbook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reordering = cookbooks.isReordering
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "all") {
            LibraryRow(
                selected = selection == null,
                enabled = !reordering,
                onClick = { onSelect(null) },
                cover = {
                    val colors = MaterialTheme.colorScheme
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (selection == null) colors.primaryContainer else colors.surfaceContainerHigh),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = if (selection == null) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        )
                    }
                },
                title = stringResource(Res.string.library_all_recipes),
                meta = recipeCount(libraryCount),
            )
        }
        item(key = "cookbooks-title") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 12.dp, top = 12.dp),
            ) {
                Text(
                    stringResource(Res.string.library_cookbooks),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (reordering) {
                    Button(onClick = { onEvent(CookbooksIntent.OnDoneReorder) }) { Text(stringResource(Res.string.common_done)) }
                } else {
                    if (cookbooks.mine.size > 1) {
                        IconButton(onClick = { onEvent(CookbooksIntent.OnStartReorder) }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = stringResource(Res.string.library_reorder_cookbooks))
                        }
                    }
                    IconButton(onClick = onNewCookbook) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(Res.string.library_new_cookbook), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        if (reordering) {
            item(key = "reorder-hint") {
                Hint(stringResource(Res.string.library_use_the_arrows_everyone_in_your))
            }
        }
        item(key = "mine-title") { SectionLabel(stringResource(Res.string.library_your_household)) }
        if (cookbooks.loaded && cookbooks.mine.isEmpty()) {
            item(key = "mine-empty") { Hint(stringResource(Res.string.library_none_yet_pick_filters_then_save)) }
        }
        items(cookbooks.mine, key = { it.id }) { cookbook ->
            val index = cookbooks.mine.indexOf(cookbook)
            CookbookLibraryRow(
                cookbook = cookbook,
                selected = cookbook.id == selection,
                enabled = !reordering,
                onClick = { onSelect(cookbook.id) },
                modifier = Modifier.animateItem(),
                trailing = if (reordering) {
                    {
                        IconButton(onClick = { onEvent(CookbooksIntent.OnMove(cookbook.id, -1)) }, enabled = index > 0) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(Res.string.library_move_up, cookbook.name))
                        }
                        IconButton(onClick = { onEvent(CookbooksIntent.OnMove(cookbook.id, 1)) }, enabled = index < cookbooks.mine.size - 1) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(Res.string.library_move_down, cookbook.name))
                        }
                    }
                } else null,
            )
        }
        if (!reordering && cookbooks.others.isNotEmpty()) {
            item(key = "others-title") { SectionLabel(stringResource(Res.string.library_other_households), Modifier.padding(top = 12.dp)) }
            items(cookbooks.others, key = { it.id }) { cookbook ->
                CookbookLibraryRow(
                    cookbook = cookbook,
                    selected = cookbook.id == selection,
                    enabled = true,
                    onClick = { onSelect(cookbook.id) },
                )
            }
        }
    }
}

@Composable
private fun CookbookLibraryRow(
    cookbook: Cookbook,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    LibraryRow(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        cover = { CookbookCover(cookbook, gap = 1.dp, modifier = Modifier.size(48.dp)) },
        title = cookbook.name,
        meta = cookbook.meta(),
        isNew = cookbook.isNew,
        public = cookbook.public,
        trailing = trailing,
        modifier = modifier,
    )
}

/** A 64dp row: cover, name with an optional New tag, and its count. Picked rows are tinted. */
@Composable
private fun LibraryRow(
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    cover: @Composable () -> Unit,
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    public: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(start = 8.dp, end = if (trailing == null) 12.dp else 0.dp, top = 8.dp, bottom = 8.dp),
    ) {
        cover()
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isNew) {
                    Text(
                        stringResource(Res.string.library_new),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimary,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(colors.primary)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                }
                if (public) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.tertiary, modifier = Modifier.size(14.dp))
                        Text(stringResource(Res.string.library_public), style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                    }
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
    )
}
