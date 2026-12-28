package dev.juanrincon.opensimmer.recipes.presentation.details.models

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.core.utils.format
import dev.juanrincon.opensimmer.recipes.domain.model.Category
import dev.juanrincon.opensimmer.recipes.domain.model.Note
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import dev.juanrincon.opensimmer.recipes.domain.model.Tag
import dev.juanrincon.opensimmer.recipes.domain.model.Tool
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

data class RecipeDetailUi(
    val id: String,
    val title: UiText,
    val image: String,
    // Swift export drops members named `description` (they clash with NSObject's).
    @OptIn(ExperimentalObjCName::class)
    @ObjCName(swiftName = "descriptionText")
    val description: UiText?,
    val rating: Double?,
    val totalTime: String?,
    val prepTime: String?,
    val performTime: String?,
    val servings: Double,
    val favorite: Boolean,
    val link: String?,
    val tags: List<Tag>,
    val categories: List<Category> = emptyList(),
    val ingredients: List<IngredientUi>,
    val instructions: List<InstructionUi>,
    val tools: List<Tool>,
    val nutrition: NutritionUi,
    val notes: List<Note>,
    val settings: Settings,
    /** The servings the recipe is written for; [servings] is what the cook scaled it to. */
    val baseServings: Double = servings,
) {

    val isParsed = ingredients.any { it.food != null }

    val formattedServings: UiText =
        uiText(if (servings > 1.0) StringKey.RecipeServings else StringKey.RecipeServing, servings.format(1))

    /** [ingredients] grouped under their headings. A member so Swift can reach it. */
    val ingredientSections: List<IngredientSection> get() = ingredients.sections()

    companion object {
        val emptyRecipe = RecipeDetailUi(
            id = "",
            title = UiText.Dynamic(""),
            image = "",
            description = UiText.Dynamic(""),
            rating = null,
            totalTime = null,
            prepTime = null,
            performTime = null,
            servings = 0.0,
            favorite = false,
            link = null,
            tags = emptyList(),
            ingredients = emptyList(),
            instructions = emptyList(),
            nutrition = NutritionUi(
                calories = "",
                carbohydrateContent = "",
                cholesterolContent = "",
                fatContent = "",
                fiberContent = "",
                proteinContent = "",
                saturatedFatContent = "",
                sodiumContent = "",
                sugarContent = "",
                transFatContent = "",
                unsaturatedFatContent = ""
            ),
            tools = emptyList(),
            notes = emptyList(),
            settings = Settings(
                public = true,
                showNutrition = false,
                showAssets = false,
                landscapeView = false,
                disableComments = true,
                locked = false
            )
        )
    }
}

/**
 * Recomputes every ingredient's [IngredientUi.quantity] for a new serving count, always from the
 * recipe's own amounts so scaling back and forth never drifts. [newServings] is clamped to at
 * least 1 — a recipe can't serve zero people. Returns this unchanged if the clamped value doesn't
 * actually change anything, so callers can cheaply detect a no-op.
 *
 * Shared by [dev.juanrincon.opensimmer.recipes.presentation.details.RecipeDetailsViewModel] and
 * [dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookModeViewModel] — both let a cook
 * scale the same recipe, and the scaling rule must stay identical between them.
 */
fun RecipeDetailUi.withServings(newServings: Double): RecipeDetailUi {
    val clamped = newServings.coerceAtLeast(1.0)
    if (clamped == servings) return this

    // A recipe without a servings count can still be scaled, relative to where it is now.
    val [from, base] = if (baseServings > 0.0) baseServings to true else servings to false
    val factor = clamped / from
    return copy(
        servings = clamped,
        ingredients = ingredients.map { ingredient ->
            val original = (if (base) ingredient.baseQuantity else ingredient.quantity)
                ?: return@map ingredient
            ingredient.copy(quantity = original * factor, scaled = clamped != baseServings)
        }
    )
}
