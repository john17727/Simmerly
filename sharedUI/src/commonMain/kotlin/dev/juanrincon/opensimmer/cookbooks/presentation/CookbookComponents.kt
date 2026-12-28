package dev.juanrincon.opensimmer.cookbooks.presentation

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.core.presentation.asString
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.cookbooks_cookbooks
import opensimmer.shared.generated.resources.cookbooks_from_household_inline
import opensimmer.shared.generated.resources.cookbooks_public
import opensimmer.shared.generated.resources.cookbooks_see_all

/** "1 recipe", "12 recipes", or nothing while the count hasn't loaded. */
@Composable
internal fun recipeCount(count: Int?): String = CookbookText.recipeCount(count).asString()

/** The count, and whose it is when it's another household's. */
@Composable
internal fun Cookbook.meta(withHousehold: Boolean = !isMine): String = CookbookText.meta(this, withHousehold).asString()

/**
 * A cookbook's cover: its first four recipes' photos in a 2×2 mosaic. A recipe whose photo won't
 * load shows a plate; a cookbook with no recipes shows a book.
 */
@Composable
internal fun CookbookCover(
    cookbook: Cookbook,
    modifier: Modifier = Modifier,
    gap: Dp = 2.dp,
    showPublic: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh)) {
        if (cookbook.coverImages.isEmpty()) {
            Icon(
                Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = colors.outline,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
            )
        } else {
            val cells = cookbook.coverImages.take(4) + List((4 - cookbook.coverImages.size).coerceAtLeast(0)) { null }
            Column(verticalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxSize()) {
                cells.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.weight(1f)) {
                        row.forEach { image -> CoverCell(image, Modifier.weight(1f).fillMaxSize()) }
                    }
                }
            }
        }
        if (showPublic && cookbook.public) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun CoverCell(image: String?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    if (image == null) {
        Box(modifier.background(colors.surfaceContainerLow))
        return
    }
    Box(modifier.background(colors.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** "Cookbooks" with See all, over a row of covers. The caller hides it when there are none. */
@Composable
internal fun CookbookShelf(
    cookbooks: List<Cookbook>,
    onOpen: (Cookbook) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 16.dp, end = 4.dp, bottom = 4.dp),
        ) {
            Text(
                stringResource(Res.string.cookbooks_cookbooks),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = onSeeAll) {
                Text(stringResource(Res.string.cookbooks_see_all))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(cookbooks, key = { it.id }) { cookbook -> ShelfCard(cookbook, onClick = { onOpen(cookbook) }) }
        }
    }
}

@Composable
private fun ShelfCard(cookbook: Cookbook, onClick: () -> Unit) {
    val label = listOf(cookbook.name, recipeCount(cookbook.total), if (cookbook.isMine) "" else stringResource(Res.string.cookbooks_from_household_inline, cookbook.householdName))
        .filter { it.isNotEmpty() }
        .joinToString(", ")
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(140.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        CookbookCover(cookbook, showPublic = true, modifier = Modifier.fillMaxWidth().height(104.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                cookbook.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                cookbook.meta(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A 72dp row on All cookbooks: small cover, name, and count. */
@Composable
internal fun CookbookRow(
    cookbook: Cookbook,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = if (leading == null) 16.dp else 0.dp, end = 8.dp),
    ) {
        leading?.invoke()
        CookbookCover(cookbook, gap = 1.dp, modifier = Modifier.size(56.dp))
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(cookbook.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(cookbook.meta(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (cookbook.public) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                        Text(stringResource(Res.string.cookbooks_public), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
        trailing?.invoke()
    }
}
