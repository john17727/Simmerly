package dev.juanrincon.simmerly.recipes.presentation.details.mappers

import dev.juanrincon.simmerly.core.presentation.PluralKey
import dev.juanrincon.simmerly.core.presentation.StringKey
import dev.juanrincon.simmerly.core.presentation.UiText
import dev.juanrincon.simmerly.core.presentation.asUiText
import dev.juanrincon.simmerly.core.presentation.uiText
import dev.juanrincon.simmerly.core.utils.capitalizeWords
import dev.juanrincon.simmerly.core.utils.nullIfEmpty
import dev.juanrincon.simmerly.recipes.domain.markdownToPlainText
import dev.juanrincon.simmerly.recipes.domain.model.Comment
import dev.juanrincon.simmerly.recipes.domain.model.Food
import dev.juanrincon.simmerly.recipes.domain.model.Ingredient
import dev.juanrincon.simmerly.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.simmerly.recipes.domain.model.Instruction
import dev.juanrincon.simmerly.recipes.domain.model.Nutrition
import dev.juanrincon.simmerly.recipes.domain.model.RecipeDetail
import dev.juanrincon.simmerly.recipes.domain.model.Unit
import dev.juanrincon.simmerly.recipes.domain.model.toText
import dev.juanrincon.simmerly.recipes.presentation.comments.models.CommentUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.FoodUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.NutritionUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.UnitUi
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

fun RecipeDetail.toRecipeDetailUi(): RecipeDetailUi = RecipeDetailUi(
    id = id,
    title = UiText.Dynamic(name),
    image = image,
    description = UiText.Dynamic(description),
    rating = rating,
    totalTime = totalTime,
    prepTime = prepTime,
    performTime = performTime,
    servings = servings,
    favorite = isFavorite,
    link = originalUrl.nullIfEmpty(),
    tags = tags,
    categories = categories,
    ingredients = ingredients.map { it.toIngredientUi() },
    instructions = instructions.mapIndexed { index, instruction -> instruction.toInstructionUi(index + 1) },
    nutrition = nutrition.toNutritionUi(),
    tools = tools,
    notes = notes,
    settings = settings
)

fun Ingredient.toIngredientUi(): IngredientUi = IngredientUi(
    referenceId = referenceId,
    quantity = quantity,
    display = display,
    food = food?.toFoodUi(),
    unit = unit?.toUnitUi(),
    note = if (display == note) null else note?.nullIfEmpty(),
    title = title?.nullIfEmpty(),
    substitutionText = substitutions?.map { it.withoutMarkdown() }?.toText(),
    linkedRecipe = linkedRecipe,
)

fun Food.toFoodUi(): FoodUi = FoodUi(
    name = name,
    pluralName = pluralName
)

fun Unit.toUnitUi(): UnitUi = UnitUi(
    name = name,
    pluralName = pluralName,
    fraction = fraction,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation
)

fun Instruction.toInstructionUi(step: Int): InstructionUi = InstructionUi(
    id = id,
    title = title.nullIfEmpty(),
    summary = formatInstructionStep(summary, step),
    hasOwnSummary = summary.isNotBlank(),
    text = text,
    images = images,
    ingredientIds = associatedIngredients.map { it.referenceId },
    timerSeconds = durationSeconds?.takeIf { it > 0 },
)

fun Nutrition.toNutritionUi(): NutritionUi = NutritionUi(
    calories = calories,
    carbohydrateContent = carbohydrateContent,
    cholesterolContent = cholesterolContent,
    fatContent = fatContent,
    fiberContent = fiberContent,
    proteinContent = proteinContent,
    saturatedFatContent = saturatedFatContent,
    sodiumContent = sodiumContent,
    sugarContent = sugarContent,
    transFatContent = transFatContent,
    unsaturatedFatContent = unsaturatedFatContent
)

fun Comment.toCommentUi(): CommentUi = CommentUi(
    id = id,
    text = text,
    author = user.fullName,
    date = formatCommentDate(createdAt),
    isAuthor = false, // TODO: Implement ability to map if user is author
    image = user.image
)

private fun formatCommentDate(date: Instant): UiText {
    val now = Clock.System.now()
    val diffMillis = now.toEpochMilliseconds() - date.toEpochMilliseconds()

    val minuteMs = 60_000L
    val hourMs = 60L * minuteMs
    val dayMs = 24L * hourMs
    val weekMs = 7L * dayMs
    val monthMs = 30L * dayMs

    return when {
        diffMillis < minuteMs -> {
            uiText(StringKey.JustNow)
        }

        diffMillis < hourMs -> {
            UiText.Plural(PluralKey.MinutesAgo, (diffMillis / minuteMs).toInt())
        }

        diffMillis < dayMs -> {
            UiText.Plural(PluralKey.HoursAgo, (diffMillis / hourMs).toInt())
        }

        diffMillis < weekMs -> {
            UiText.Plural(PluralKey.DaysAgo, (diffMillis / dayMs).toInt())
        }

        diffMillis < monthMs -> {
            UiText.Plural(PluralKey.WeeksAgo, (diffMillis / weekMs).toInt())
        }

        else -> {
            val localDateTime = date.toLocalDateTime(TimeZone.currentSystemDefault())
            val dayName =
                localDateTime.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
            val monthName = localDateTime.month.name.lowercase().replaceFirstChar { it.uppercase() }
            "$dayName, $monthName ${localDateTime.day}, ${localDateTime.year}".asUiText()
        }
    }
}

private fun formatInstructionStep(title: String, step: Int): UiText =
    if (title.isBlank()) uiText(StringKey.RecipeStepNumber, step) else title.capitalizeWords().asUiText()

private fun IngredientSubstitution.withoutMarkdown() =
    copy(foodName = foodName?.markdownToPlainText(), note = note.markdownToPlainText())
