package dev.juanrincon.opensimmer.recipes.presentation.cookmode.models

import dev.juanrincon.opensimmer.recipes.domain.ParsedDuration
import dev.juanrincon.opensimmer.recipes.domain.parseDurations
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import kotlin.time.Duration.Companion.seconds

/**
 * One instruction resolved for Cook Mode: its position, its chip-ready ingredients, and the
 * durations it offers timers for. A timer set on the step in the editor comes first, ahead of any
 * found in its text, so it's the one the step suggests.
 */
data class CookStepUi(
    val index: Int,
    val instruction: InstructionUi,
    val ingredients: List<IngredientUi>,
    val detectedDurations: List<ParsedDuration>
) {
    /** Whether the suggested timer was set by hand rather than read out of the text. */
    val hasSetTimer: Boolean get() = instruction.timerSeconds != null
}

/** Builds the ordered list of cook steps from a loaded recipe. Empty for a recipe with no
 * instructions — callers must handle that case (see [RecipeDetailUi.instructions]). */
fun RecipeDetailUi.toCookSteps(): List<CookStepUi> {
    val ingredientsById = ingredients.associateBy { it.referenceId }
    return instructions.mapIndexed { index, instruction ->
        CookStepUi(
            index = index,
            instruction = instruction,
            ingredients = instruction.ingredientIds.mapNotNull { ingredientsById[it] },
            detectedDurations = listOfNotNull(
                instruction.timerSeconds?.let { ParsedDuration(it.seconds, sourceText = "") }
            ) + parseDurations(instruction.text)
        )
    }
}
