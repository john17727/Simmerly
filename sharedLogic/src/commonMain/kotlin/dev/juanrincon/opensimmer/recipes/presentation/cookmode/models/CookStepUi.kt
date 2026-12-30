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
 * found in its text. A time in the text that the set timer already covers isn't offered again.
 */
data class CookStepUi(
    val index: Int,
    val instruction: InstructionUi,
    val ingredients: List<IngredientUi>,
    val detectedDurations: List<ParsedDuration>
) {
    /** Whether the first of [detectedDurations] was set by hand rather than read out of the text. */
    val hasSetTimer: Boolean get() = instruction.timerSeconds != null
}

/** Builds the ordered list of cook steps from a loaded recipe. Empty for a recipe with no
 * instructions — callers must handle that case (see [RecipeDetailUi.instructions]). */
fun RecipeDetailUi.toCookSteps(): List<CookStepUi> {
    val ingredientsById = ingredients.associateBy { it.referenceId }
    return instructions.mapIndexed { index, instruction ->
        val set = instruction.timerSeconds?.let { ParsedDuration(it.seconds, sourceText = "") }
        val inText = parseDurations(instruction.text).distinctBy { it.duration to it.upperBound }
        CookStepUi(
            index = index,
            instruction = instruction,
            ingredients = instruction.ingredientIds.mapNotNull { ingredientsById[it] },
            detectedDurations = listOfNotNull(set) + inText.filterNot { time ->
                set != null && set.duration in time.duration..(time.upperBound ?: time.duration)
            }
        )
    }
}
