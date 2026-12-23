package dev.juanrincon.simmerly.recipes.presentation.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.juanrincon.simmerly.core.presentation.SimmerlyMarkdown
import dev.juanrincon.simmerly.core.presentation.StepperPill
import dev.juanrincon.simmerly.core.presentation.ifTrue
import dev.juanrincon.simmerly.recipes.domain.model.Note
import dev.juanrincon.simmerly.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.sections
import dev.juanrincon.simmerly.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.NutritionUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.entries
import dev.juanrincon.simmerly.recipes.presentation.shared.IngredientChipRow
import dev.juanrincon.simmerly.theme.LocalAmountFormat
import dev.juanrincon.simmerly.theme.Simmerly
import dev.juanrincon.simmerly.theme.scaledForRecipe
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_fewer_servings
import simmerly.shared.generated.resources.common_more_servings
import simmerly.shared.generated.resources.recipe_action_add_to_shopping_list
import simmerly.shared.generated.resources.recipe_ingredients
import simmerly.shared.generated.resources.recipe_instructions
import simmerly.shared.generated.resources.recipe_notes
import simmerly.shared.generated.resources.recipe_nutrition
import simmerly.shared.generated.resources.recipe_nutrition_tile_cal
import simmerly.shared.generated.resources.recipe_nutrition_tile_carbs
import simmerly.shared.generated.resources.recipe_nutrition_tile_fat
import simmerly.shared.generated.resources.recipe_nutrition_tile_protein
import simmerly.shared.generated.resources.recipe_tools

/** Inner padding shared by the sections that sit inside a card on every layout. */
private val SECTION_PADDING = 20.dp

/**
 * Width of the quantity column in an ingredient row. Fixed rather than intrinsic so every
 * ingredient name starts on the same vertical line, as the design draws it — a ragged left edge is
 * what a wrap-content quantity column would give on a recipe mixing "24" with "1/2 bunch".
 *
 * Wider than the design's 78px: that artboard used abbreviated units ("1 tbsp"), but Mealie spells
 * them out when a unit has useAbbreviation off, and "2 tablespoons" has to fit on one line.
 */
private val INGREDIENT_QUANTITY_WIDTH = 104.dp

/** Gap between ingredient columns when the ingredients are laid out as a grid. */
private val INGREDIENT_COLUMN_GAP = 24.dp

@Composable
internal fun IngredientAndToolView(
    recipe: RecipeDetailUi,
    onAddServingButtonClick: () -> Unit,
    onRemoveServingButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToListClick: () -> Unit = {},
    columns: Int = 1,
) {
    Column(modifier = modifier.padding(SECTION_PADDING)) {
        // The heading and a single − servings + pill share one row.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(Res.string.recipe_ingredients), style = MaterialTheme.typography.headlineSmall)
            StepperPill(
                label = recipe.formattedServings,
                showButtons = recipe.isParsed,
                canDecrease = recipe.servings > 1,
                onDecrease = onRemoveServingButtonClick,
                onIncrease = onAddServingButtonClick,
                decreaseDescription = stringResource(Res.string.common_fewer_servings),
                increaseDescription = stringResource(Res.string.common_more_servings),
            )
        }
        val sections = remember(recipe.ingredients) { recipe.ingredients.sections() }
        Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            sections.forEachIndexed { sectionIndex, section ->
                section.title?.let { title ->
                    // The darkest primary tone (lightest in dark mode), so headings stand apart from ingredient text.
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(top = if (sectionIndex == 0) 0.dp else 20.dp, bottom = 4.dp)
                    )
                }
                // Filled row by row, so with several columns the ingredients read left to right.
                section.ingredients.chunked(columns).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(INGREDIENT_COLUMN_GAP)
                    ) {
                        row.forEach { ingredient ->
                            IngredientEntry(ingredient, modifier = Modifier.weight(1f), rowIndex != 0)
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (recipe.tools.isNotEmpty()) {
            Text(
                stringResource(Res.string.recipe_tools),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
            recipe.tools.forEach { tool ->
                Text(tool.name, style = MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedButton(
            onClick = onAddToListClick,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(40.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Default.ListAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                stringResource(Res.string.recipe_action_add_to_shopping_list),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun IngredientEntry(
    ingredient: IngredientUi,
    modifier: Modifier = Modifier,
    hasDivider: Boolean = true
) {
    Column(modifier = modifier) {
        if (hasDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = ingredient.formattedQuantity(LocalAmountFormat.current).orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.width(INGREDIENT_QUANTITY_WIDTH)
            )
            Column {
                val nameStyle = MaterialTheme.typography.bodyMedium.scaledForRecipe()
                if (ingredient.food == null) {
                    // A line Mealie couldn't parse shows as typed, markdown included.
                    SimmerlyMarkdown(ingredient.formattedDisplay, textStyle = nameStyle)
                } else {
                    Text(ingredient.formattedDisplay, style = nameStyle)
                }
                ingredient.note?.takeIf { it.isNotBlank() }?.let { note ->
                    SimmerlyMarkdown(
                        note,
                        textStyle = MaterialTheme.typography.bodySmall,
                        color = Simmerly.Neutral500
                    )
                }
                ingredient.substitutionText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Simmerly.Neutral500)
                }
            }
        }
    }
}

@Composable
internal fun InstructionView(
    instructions: List<InstructionUi>,
    ingredients: List<IngredientUi>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(SECTION_PADDING),
    imagesOnSide: Boolean = false,
) {
    val ingredientsById = remember(ingredients) { ingredients.associateBy { it.referenceId } }
    Column(modifier = modifier.padding(contentPadding)) {
        Text(stringResource(Res.string.recipe_instructions), style = MaterialTheme.typography.headlineSmall)
        instructions.forEachIndexed { index, instruction ->
            // A step's title is the heading of the section it starts, the same way Mealie stores
            // ingredient sections on their first ingredient.
            val section = instruction.title?.trim()?.takeIf { it.isNotEmpty() }
            if (section != null) {
                if (index != 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    section,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = if (index == 0) 16.dp else 24.dp)
                )
            }
            InstructionEntry(
                stepNumber = index + 1,
                instruction = instruction,
                ingredients = instruction.ingredientIds.mapNotNull { ingredientsById[it] },
                // Only the first step clears the heading; the rest butt up against the divider
                // that closes the step above them. A section heading already draws that divider.
                modifier = Modifier.fillMaxWidth().ifTrue(index == 0 && section == null) { padding(top = 12.dp) },
                hasDivider = index != 0 && section == null,
                imagesOnSide = imagesOnSide
            )
        }
    }
}

@Composable
private fun InstructionEntry(
    stepNumber: Int,
    instruction: InstructionUi,
    ingredients: List<IngredientUi>,
    modifier: Modifier = Modifier,
    hasDivider: Boolean = true,
    imagesOnSide: Boolean = false
) {
    Column(modifier = modifier) {
        if (hasDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            ) {
                Text(
                    stepNumber.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Skip the generated "Step N" heading — the badge to the left already says it.
                    if (instruction.hasOwnSummary && instruction.summary.isNotBlank()) {
                        Text(
                            instruction.summary,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IngredientChipRow(ingredients, modifier = Modifier.fillMaxWidth())
                    SimmerlyMarkdown(
                        instruction.text,
                        // The design's 16/27 step metrics.
                        textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 27.sp).scaledForRecipe(),
                        modifier = Modifier.widthIn(max = INSTRUCTION_TEXT_MAX_WIDTH)
                    )
                    if (!imagesOnSide) {
                        InstructionImages(instruction.images)
                    }
                }
                if (imagesOnSide && instruction.images.isNotEmpty()) {
                    InstructionImages(
                        instruction.images,
                        modifier = Modifier.width(INSTRUCTION_SIDE_IMAGE_WIDTH)
                    )
                }
            }
        }
    }
}

@Composable
private fun InstructionImages(images: List<String>, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        images.forEach { image ->
            AsyncImage(
                model = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = INSTRUCTION_IMAGE_MAX_WIDTH)
                    .fillMaxWidth()
                    .height(INSTRUCTION_IMAGE_HEIGHT)
                    .clip(MaterialTheme.shapes.medium)
            )
        }
    }
}

// Measure caps from the design. Instruction prose is capped so a wide desktop pane keeps a
// readable line length instead of stretching to the full column, and step photos are cropped to a
// consistent band rather than each taking whatever height its aspect ratio implies.
private val INSTRUCTION_TEXT_MAX_WIDTH = 640.dp
private val INSTRUCTION_IMAGE_MAX_WIDTH = 560.dp
private val INSTRUCTION_IMAGE_HEIGHT = 260.dp

/** Width of the photo column when step images sit beside the step text. */
private val INSTRUCTION_SIDE_IMAGE_WIDTH = 240.dp

@Composable
internal fun NotesView(notes: List<Note>, modifier: Modifier = Modifier, columns: Int = 1) {
    Column(
        modifier = modifier.padding(SECTION_PADDING),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(stringResource(Res.string.recipe_notes), style = MaterialTheme.typography.headlineSmall)
        notes.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(INGREDIENT_COLUMN_GAP)) {
                row.forEach { note ->
                    NoteEntry(note, modifier = Modifier.weight(1f))
                }
                // Keep a short last row aligned to the same column width.
                repeat(columns.coerceAtLeast(1) - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NoteEntry(note: Note, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (note.title.isNotEmpty()) {
            Text(
                note.title, style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        SimmerlyMarkdown(note.text, textStyle = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun NutritionView(
    nutrition: NutritionUi,
    modifier: Modifier = Modifier,
    tileColumns: Int = 4,
) {
    val entries = nutrition.entries
    Column(modifier = modifier.padding(SECTION_PADDING)) {
        Text(
            stringResource(Res.string.recipe_nutrition),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        // Headline stats as tiles, the remainder as a two-column list.
        val tiles = NUTRITION_TILE_LABELS.mapNotNull { [label, short] ->
            entries.firstOrNull { it.label == label }?.let { short to it.value.abbreviateUnit() }
        }
        tiles.chunked(tileColumns).forEachIndexed { rowIndex, tileRow ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (rowIndex == 0) 0.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                tileRow.forEach { [short, value] ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            stringResource(short),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(value, style = MaterialTheme.typography.headlineMedium)
                    }
                }
                repeat(tileColumns - tileRow.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        entries.filter { e -> NUTRITION_TILE_LABELS.none { it.first == e.label } }.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(INGREDIENT_COLUMN_GAP)) {
                row.forEach { entry ->
                    NutritionEntry(entry.label, entry.value, modifier = Modifier.weight(1f))
                }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "30 grams" -> "30g", "400 milligrams" -> "400mg", "620 kilocalories" -> "620 kcal". */
private fun String.abbreviateUnit(): String = this
    .replace(Regex("""\s*milligrams?\b""", RegexOption.IGNORE_CASE), "mg")
    .replace(Regex("""\s*grams?\b""", RegexOption.IGNORE_CASE), "g")
    .replace(Regex("""\s*(kilocalories|calories)\b""", RegexOption.IGNORE_CASE), " kcal")

/** Headline nutrition facts shown as tiles on wider layouts: full label to the short form shown. */
private val NUTRITION_TILE_LABELS = listOf(
    "Calories" to Res.string.recipe_nutrition_tile_cal,
    "Protein" to Res.string.recipe_nutrition_tile_protein,
    "Carbohydrates" to Res.string.recipe_nutrition_tile_carbs,
    "Fat" to Res.string.recipe_nutrition_tile_fat,
)

@Composable
private fun NutritionEntry(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    hasDivider: Boolean = true
) {
    Column(modifier = modifier) {
        if (hasDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
