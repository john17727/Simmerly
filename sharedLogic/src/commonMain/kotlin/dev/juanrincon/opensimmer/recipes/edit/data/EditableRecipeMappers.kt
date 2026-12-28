package dev.juanrincon.opensimmer.recipes.edit.data

import dev.juanrincon.opensimmer.core.utils.format
import dev.juanrincon.opensimmer.recipes.data.mappers.formatSeconds
import dev.juanrincon.opensimmer.recipes.data.remote.dto.FoodDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.NutritionDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.SubstitutionDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.UnitDto
import dev.juanrincon.opensimmer.recipes.domain.model.Food
import dev.juanrincon.opensimmer.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.opensimmer.recipes.domain.model.Nutrition
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import dev.juanrincon.opensimmer.recipes.domain.model.Unit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditNote
import dev.juanrincon.opensimmer.recipes.edit.domain.EditOrganizer
import dev.juanrincon.opensimmer.recipes.edit.domain.EditStep
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import dev.juanrincon.opensimmer.recipes.edit.domain.formatQuantity
import dev.juanrincon.opensimmer.recipes.edit.domain.newEditKey
import kotlin.math.roundToInt

/**
 * The editor's starting copy, from the recipe as the server sends it. This is the lossless source:
 * times as typed, step text with any embedded pictures.
 */
internal fun RecipeDetailDto.toEditable(): EditableRecipe = EditableRecipe(
    name = name,
    description = description.orEmpty(),
    servings = recipeServings.roundToInt(),
    yieldQuantity = yieldText(recipeYieldQuantity),
    yieldText = recipeYield.orEmpty(),
    // Some recipes keep only the seconds (set by the server or another app); show those as text,
    // the same way the recipe page does.
    prepTime = timeText(prepTime, prepTimeSeconds),
    cookTime = timeText(performTime, performTimeSeconds),
    totalTime = timeText(totalTime, totalTimeSeconds),
    categories = recipeCategory.map { EditOrganizer(it.id, it.name) },
    tags = tags.map { EditOrganizer(it.id, it.name) },
    tools = tools.map { EditOrganizer(it.id, it.name) },
    originalUrl = orgURL.orEmpty(),
    ingredients = recipeIngredient.toEditRows(
        quantity = { it.quantity }, unit = { it.unit?.toEdit() }, food = { it.food?.toEdit() },
        note = { it.note }, display = { it.display }, title = { it.title }, referenceId = { it.referenceId },
        linkedRecipe = { it.referencedRecipe?.let { recipe -> recipe.name.orEmpty() } },
        substitutions = { ing -> ing.substitutions?.map { it.toEdit() } },
    ),
    steps = recipeInstructions.map { step ->
        EditStep(
            key = step.id,
            id = step.id,
            title = step.title,
            summary = step.summary,
            text = step.text,
            linkedKeys = step.ingredientReferences.map { it.referenceId },
            timerMinutes = (step.durationSeconds ?: 0) / 60,
        )
    },
    nutrition = nutrition.toMap(),
    notes = notes.map { EditNote(key = newEditKey(), title = it.title, text = it.text) },
)

/**
 * The starting copy from the cache, for opening the editor offline. The cache shortens times and
 * takes pictures out of step text, so those are put back as best it can: Save only sends what
 * the user changed, so untouched fields stay exactly as they are on the server.
 */
internal fun RecipeDetail.toEditable(): EditableRecipe = EditableRecipe(
    name = name,
    description = description,
    servings = servings.roundToInt(),
    yieldQuantity = yieldText(recipeYieldQuantity),
    yieldText = recipeYield,
    prepTime = prepTime.orEmpty(),
    cookTime = performTime.orEmpty(),
    totalTime = totalTime.orEmpty(),
    categories = categories.map { EditOrganizer(it.id, it.name) },
    tags = tags.map { EditOrganizer(it.id, it.name) },
    tools = tools.map { EditOrganizer(it.id, it.name) },
    originalUrl = originalUrl,
    ingredients = ingredients.toEditRows(
        quantity = { it.quantity }, unit = { it.unit?.toEdit() }, food = { it.food?.toEdit() },
        note = { it.note }, display = { it.display }, title = { it.title }, referenceId = { it.referenceId },
        linkedRecipe = { it.linkedRecipe },
        substitutions = { ing -> ing.substitutions?.map { it.toEdit() } },
    ),
    steps = instructions.map { step ->
        val pictures = step.images.joinToString("") { "\n<img src=\"$it\">" }
        EditStep(
            key = step.id,
            id = step.id,
            title = step.title,
            summary = step.summary,
            text = step.text + pictures,
            linkedKeys = step.associatedIngredients.map { it.referenceId },
            timerMinutes = (step.durationSeconds ?: 0) / 60,
        )
    },
    nutrition = nutrition.toMap(),
    notes = notes.map { EditNote(key = newEditKey(), title = it.title, text = it.text) },
)

private fun yieldText(quantity: Double): String = if (quantity == 0.0) "" else quantity.format()

/** Turns Mealie's flat list (section = title on its first ingredient) into section and item rows. */
private inline fun <T> List<T>.toEditRows(
    quantity: (T) -> Double?,
    unit: (T) -> EditUnit?,
    food: (T) -> EditFood?,
    note: (T) -> String?,
    display: (T) -> String,
    title: (T) -> String?,
    referenceId: (T) -> String,
    linkedRecipe: (T) -> String?,
    substitutions: (T) -> List<EditSubstitution>?,
): List<EditIngredient> = flatMap { ing ->
    val ref = referenceId(ing)
    val section = title(ing)?.takeIf { it.isNotBlank() }?.let { EditIngredient.Section("s-$ref", it) }
    val f = food(ing)
    val u = unit(ing)
    val q = quantity(ing)
    val n = note(ing).orEmpty()
    val recipe = linkedRecipe(ing)
    // No food, unit or amount: Mealie keeps the whole line in the note. That's plain text.
    val plain = f == null && recipe == null && u == null && (q == null || q == 0.0)
    val item = if (plain) {
        EditIngredient.Item(key = ref, raw = n.ifBlank { display(ing) }, substitutions = substitutions(ing))
    } else {
        EditIngredient.Item(
            key = ref, quantity = formatQuantity(q), unit = u, food = f, note = n, linkedRecipe = recipe,
            substitutions = substitutions(ing),
        )
    }
    listOfNotNull(section, item)
}

private fun UnitDto.toEdit() = EditUnit(
    id = id, name = name, pluralName = pluralName, abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation, useAbbreviation = useAbbreviation,
)

private fun Unit.toEdit() = EditUnit(
    id = id, name = name, pluralName = pluralName, abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation, useAbbreviation = useAbbreviation,
)

private fun SubstitutionDto.toEdit() = EditSubstitution(
    food = substituteFoodId?.let { EditFood(id = it, name = substituteFood?.name.orEmpty()) },
    note = note.orEmpty(),
)

private fun IngredientSubstitution.toEdit() = EditSubstitution(
    food = foodId?.let { EditFood(id = it, name = foodName.orEmpty()) },
    note = note,
)

private fun FoodDto.toEdit() = EditFood(id = id, name = name, pluralName = pluralName)

private fun Food.toEdit() = EditFood(id = id, name = name, pluralName = pluralName)

private fun NutritionDto.toMap(): Map<Nutrient, String> = buildMap {
    calories?.let { put(Nutrient.Calories, it) }
    proteinContent?.let { put(Nutrient.Protein, it) }
    carbohydrateContent?.let { put(Nutrient.Carbohydrates, it) }
    fatContent?.let { put(Nutrient.Fat, it) }
    saturatedFatContent?.let { put(Nutrient.SaturatedFat, it) }
    unsaturatedFatContent?.let { put(Nutrient.UnsaturatedFat, it) }
    transFatContent?.let { put(Nutrient.TransFat, it) }
    fiberContent?.let { put(Nutrient.Fiber, it) }
    sugarContent?.let { put(Nutrient.Sugar, it) }
    sodiumContent?.let { put(Nutrient.Sodium, it) }
    cholesterolContent?.let { put(Nutrient.Cholesterol, it) }
}.filterValues { it.isNotBlank() }

private fun Nutrition.toMap(): Map<Nutrient, String> = buildMap {
    calories?.let { put(Nutrient.Calories, it) }
    proteinContent?.let { put(Nutrient.Protein, it) }
    carbohydrateContent?.let { put(Nutrient.Carbohydrates, it) }
    fatContent?.let { put(Nutrient.Fat, it) }
    saturatedFatContent?.let { put(Nutrient.SaturatedFat, it) }
    unsaturatedFatContent?.let { put(Nutrient.UnsaturatedFat, it) }
    transFatContent?.let { put(Nutrient.TransFat, it) }
    fiberContent?.let { put(Nutrient.Fiber, it) }
    sugarContent?.let { put(Nutrient.Sugar, it) }
    sodiumContent?.let { put(Nutrient.Sodium, it) }
    cholesterolContent?.let { put(Nutrient.Cholesterol, it) }
}.filterValues { it.isNotBlank() }

private fun timeText(text: String?, seconds: Int?): String =
    text?.takeIf { it.isNotBlank() } ?: formatSeconds(seconds).orEmpty()
