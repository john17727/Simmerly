package dev.juanrincon.opensimmer.recipes.presentation.details.mappers

import dev.juanrincon.opensimmer.core.presentation.PluralKey
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.longDayYearLabel
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.core.utils.capitalizeWords
import dev.juanrincon.opensimmer.core.utils.nullIfEmpty
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText
import dev.juanrincon.opensimmer.recipes.domain.model.Comment
import dev.juanrincon.opensimmer.recipes.domain.model.Food
import dev.juanrincon.opensimmer.recipes.domain.model.Ingredient
import dev.juanrincon.opensimmer.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.opensimmer.recipes.domain.model.Instruction
import dev.juanrincon.opensimmer.recipes.domain.model.Nutrition
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import dev.juanrincon.opensimmer.recipes.domain.model.Unit
import dev.juanrincon.opensimmer.recipes.domain.model.toText
import dev.juanrincon.opensimmer.recipes.presentation.comments.models.CommentUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.FoodUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.NutritionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.UnitUi
import kotlinx.datetime.TimeZoneContext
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

/** [currentUserId] is null until it's known, and then nobody is the author. */
fun Comment.toCommentUi(currentUserId: String?): CommentUi = CommentUi(
    id = id,
    text = text,
    author = user.fullName,
    date = formatCommentDate(createdAt),
    isAuthor = user.id == currentUserId,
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

        else -> date.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date.longDayYearLabel().asUiText()
    }
}

private fun formatInstructionStep(title: String, step: Int): UiText =
    if (title.isBlank()) uiText(StringKey.RecipeStepNumber, step) else title.capitalizeWords().asUiText()

private fun IngredientSubstitution.withoutMarkdown() =
    copy(foodName = foodName?.markdownToPlainText(), note = note.markdownToPlainText())
