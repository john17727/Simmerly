package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_opensimmer
import opensimmer.shared.generated.resources.opensimmer_logo

private const val COLUMNS = 5
private val COMPACT_GAP = 8.dp

/**
 * Phone layout: five columns over three rows, bled past both edges so the grid
 * reads as a band rather than a boxed-in tile. Denser and shorter than the
 * desktop grid, which matters because the whole form sits below it.
 */
@Composable
internal fun WelcomeCollageCompact(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val overflow = maxWidth / 8
        val rowWidth = maxWidth + overflow * 2
        val cellSize = (rowWidth - COMPACT_GAP * (COLUMNS - 1)) / COLUMNS

        Row(
            modifier = Modifier.layout { measurable, constraints ->
                val overflowPx = overflow.roundToPx()
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = constraints.maxWidth + overflowPx * 2,
                        maxWidth = constraints.maxWidth + overflowPx * 2
                    )
                )
                layout(constraints.maxWidth, placeable.height) {
                    placeable.place(-overflowPx, 0)
                }
            },
            horizontalArrangement = Arrangement.spacedBy(COMPACT_GAP)
        ) {
            CompactColumn {
                RecipeSquareImage("drawable/recipe_1.jpg", cellSize)
                RecipeSquareImage("drawable/recipe_2.jpg", cellSize)
                ColorBlock(MaterialTheme.colorScheme.tertiary, cellSize)
            }
            CompactColumn {
                ColorBlock(MaterialTheme.colorScheme.secondaryContainer, cellSize)
                LogoCell(cellSize)
                RecipeCircleImage("drawable/recipe_3.jpg", cellSize)
            }
            CompactColumn {
                RecipeSquareImage("drawable/recipe_5.jpg", cellSize)
                ColorBlock(MaterialTheme.colorScheme.primary, cellSize)
                RecipeSquareImage("drawable/recipe_6.jpg", cellSize)
            }
            CompactColumn {
                RecipeSquareImage("drawable/recipe_7.jpg", cellSize)
                RecipeCircleImage("drawable/recipe_8.jpg", cellSize)
                RecipeSquareImage("drawable/recipe_9.jpg", cellSize)
            }
            CompactColumn {
                RecipeSquareImage("drawable/recipe_10.jpg", cellSize)
                RecipeSquareImage("drawable/recipe_11.jpg", cellSize)
                ColorBlock(MaterialTheme.colorScheme.tertiaryContainer, cellSize)
            }
        }
    }
}

/**
 * Two-pane layouts: the same five columns over four rows, bled past the left edge of the panel.
 * The desktop design rounds and spaces it a little more than the foldable one.
 */
@Composable
internal fun WelcomeCollageExpanded(desktop: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val gap = if (desktop) 12.dp else 10.dp
        val corner = RoundedCornerShape(if (desktop) 16.dp else 12.dp)
        val bleed = if (desktop) maxWidth / 10 else 56.dp
        val endInset = if (desktop) 40.dp else 32.dp
        val gridWidth = maxWidth + bleed - endInset
        val cellSize = (gridWidth - gap * (COLUMNS - 1)) / COLUMNS

        Column(
            modifier = Modifier.layout { measurable, constraints ->
                val width = gridWidth.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) {
                    placeable.place(-bleed.roundToPx(), 0)
                }
            },
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            CollageRow(gap) {
                RecipeSquareImage("drawable/recipe_1.jpg", cellSize, corner)
                ColorBlock(MaterialTheme.colorScheme.secondaryContainer, cellSize, corner)
                RecipeSquareImage("drawable/recipe_5.jpg", cellSize, corner)
                RecipeSquareImage("drawable/recipe_7.jpg", cellSize, corner)
                RecipeSquareImage("drawable/recipe_10.jpg", cellSize, corner)
            }
            CollageRow(gap) {
                RecipeSquareImage("drawable/recipe_2.jpg", cellSize, corner)
                LogoCell(cellSize)
                ColorBlock(MaterialTheme.colorScheme.primary, cellSize, corner)
                RecipeCircleImage("drawable/recipe_8.jpg", cellSize)
                RecipeSquareImage("drawable/recipe_11.jpg", cellSize, corner)
            }
            CollageRow(gap) {
                ColorBlock(MaterialTheme.colorScheme.tertiary, cellSize, corner)
                RecipeCircleImage("drawable/recipe_3.jpg", cellSize)
                RecipeSquareImage("drawable/recipe_6.jpg", cellSize, corner)
                RecipeSquareImage("drawable/recipe_9.jpg", cellSize, corner)
                ColorBlock(MaterialTheme.colorScheme.tertiaryContainer, cellSize, corner)
            }
            CollageRow(gap) {
                RecipeSquareImage("drawable/recipe_12.jpg", cellSize, corner)
                ColorBlock(MaterialTheme.colorScheme.secondaryContainer, cellSize, CircleShape)
                RecipeCircleImage("drawable/recipe_13.jpg", cellSize)
                ColorBlock(MaterialTheme.colorScheme.tertiary, cellSize, corner)
                RecipeSquareImage("drawable/recipe_14.jpg", cellSize, corner)
            }
        }
    }
}

@Composable
private fun CompactColumn(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(COMPACT_GAP)) { content() }
}

@Composable
private fun CollageRow(gap: Dp, content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap), content = content)
}

@Composable
private fun RecipeSquareImage(path: String, size: Dp, shape: Shape = MaterialTheme.shapes.medium) {
    AsyncImage(
        model = Res.getUri(path), // Need to use Res.getUri(path) see: https://github.com/coil-kt/coil/issues/2812
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(shape)
    )
}

@Composable
private fun RecipeCircleImage(path: String, size: Dp) {
    AsyncImage(
        model = Res.getUri(path), // Need to use Res.getUri(path) see: https://github.com/coil-kt/coil/issues/2812
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape)
    )
}

@Composable
private fun ColorBlock(color: Color, size: Dp, shape: Shape = MaterialTheme.shapes.medium) {
    Box(modifier = Modifier.size(size).background(color, shape))
}

@Composable
private fun LogoCell(size: Dp) {
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(Res.drawable.opensimmer_logo),
            contentDescription = stringResource(Res.string.common_opensimmer),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
            modifier = Modifier.sizeIn(maxWidth = size * 0.56f, maxHeight = size * 0.56f)
        )
    }
}
