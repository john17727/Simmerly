package dev.juanrincon.opensimmer.recipes.data.mappers

import dev.juanrincon.opensimmer.core.domain.dateStringToInstant
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CommentEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.FoodEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.IngredientEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.StoredSubstitution
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.InstructionEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.NoteEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.NutritionEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.SettingsEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UnitEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.CommentWithRelations
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.IngredientWithRelations
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.InstructionWithRelations
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.RecipeDetailWithRelations
import dev.juanrincon.opensimmer.recipes.data.remote.dto.CategoryDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.CommentDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.FoodDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.IngredientDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.InstructionDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.NoteDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.NutritionDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.SettingsDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.TagDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.ToolDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.UnitDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.UserDto
import kotlin.time.Instant

internal fun RecipeSummaryDto.toEntity() = RecipeEntity(
    id = id,
    userId = userId,
    householdId = householdId,
    groupId = groupId,
    name = name,
    slug = slug,
    image = image.orEmpty(),
    servings = recipeServings,
    yieldQuantity = recipeYieldQuantity,
    yield = recipeYield.orEmpty(),
    totalTime = totalTime ?: formatSeconds(totalTimeSeconds),
    prepTime = prepTime ?: formatSeconds(prepTimeSeconds),
    performTime = performTime ?: formatSeconds(performTimeSeconds),
    description = description.orEmpty(),
    rating = rating,
    originalUrl = orgURL.orEmpty(),
    dateAdded = dateStringToInstant(dateAdded),
    dateUpdated = Instant.parse(dateUpdated),
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt),
    lastMade = lastMade?.let { Instant.parse(it) },
    nutrition = NutritionEntity.empty(),
    settings = SettingsEntity.empty(),
    totalTimeSeconds = totalTimeSeconds,
)

internal fun RecipeDetailDto.toEntityWithRelations(): RecipeDetailWithRelations {
    val ingredients = recipeIngredient.map { it.toEntityWithRelations(this.id) }
    return RecipeDetailWithRelations(
        recipe = this.toEntity(),
        categories = recipeCategory.map { it.toEntity() },
        tags = tags.map { it.toEntity() },
        tools = tools.map { it.toEntity() },
        ingredients = ingredients,
        instructions = recipeInstructions.map { it.toEntityWithRelations(this.id, ingredients) },
        notes = notes.map { it.toEntity(this.id) },
        comments = comments.map { it.toEntityWithRelations() }
    )
}

internal fun RecipeDetailDto.toEntity() = RecipeEntity(
    id = id,
    userId = userId,
    householdId = householdId,
    groupId = groupId,
    name = name,
    slug = slug,
    image = image.orEmpty(),
    servings = recipeServings,
    yieldQuantity = recipeYieldQuantity,
    yield = recipeYield.orEmpty(),
    totalTime = totalTime ?: formatSeconds(totalTimeSeconds),
    prepTime = prepTime ?: formatSeconds(prepTimeSeconds),
    performTime = performTime ?: formatSeconds(performTimeSeconds),
    description = description.orEmpty(),
    rating = rating,
    originalUrl = orgURL.orEmpty(),
    dateAdded = dateStringToInstant(dateAdded),
    dateUpdated = Instant.parse(dateUpdated),
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt),
    lastMade = lastMade?.let { Instant.parse(it) },
    nutrition = nutrition.toEntity(),
    settings = settings.toEntity(),
    totalTimeSeconds = totalTimeSeconds,
)

internal fun NutritionDto.toEntity() = NutritionEntity(
    calories = calories,
    carbohydrates = carbohydrateContent,
    cholesterol = cholesterolContent,
    fat = fatContent,
    fiber = fiberContent,
    protein = proteinContent,
    saturatedFat = saturatedFatContent,
    sodium = sodiumContent,
    sugar = sugarContent,
    transFat = transFatContent,
    unsaturatedFat = unsaturatedFatContent
)

internal fun SettingsDto.toEntity() = SettingsEntity(
    public = public,
    showNutrition = showNutrition,
    showAssets = showAssets,
    landscapeView = landscapeView,
    disableComments = disableComments,
    locked = locked
)

// TODO: Migrate these to their own mappers once their feature is implemented
internal fun CategoryDto.toEntity() = CategoryEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = slug
)

internal fun TagDto.toEntity() = TagEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = slug
)

internal fun ToolDto.toEntity() = ToolEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = slug
)

internal fun IngredientDto.toEntityWithRelations(recipeId: String) = IngredientWithRelations(
    ingredient = this.toEntity(recipeId),
    unit = unit?.toEntity(),
    food = food?.toEntity()
)

internal fun IngredientDto.toEntity(recipeId: String) = IngredientEntity(
    id = referenceId,
    recipeId = recipeId,
    quantity = quantity,
    unitId = unit?.id,
    foodId = food?.id,
    note = note,
    display = display,
    title = title,
    originalText = originalText,
    substitutions = substitutions?.map {
        StoredSubstitution(it.substituteFoodId, it.substituteFood?.name, it.note.orEmpty())
    },
    linkedRecipe = referencedRecipe?.let { it.name.orEmpty() },
)

internal fun UnitDto.toEntity() = UnitEntity(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    fraction = fraction,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt)
)

internal fun FoodDto.toEntity() = FoodEntity(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    labelId = labelId,
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt)
)

internal fun InstructionDto.toEntityWithRelations(
    recipeId: String,
    ingredients: List<IngredientWithRelations>
): InstructionWithRelations {
    val ingredientsById = ingredients.associateBy { it.ingredient.id }
    return InstructionWithRelations(
        instruction = this.toEntity(recipeId),
        // References pointing at an ingredient the recipe no longer has are skipped
        ingredients = ingredientReferences.mapNotNull { ingredientsById[it.referenceId] }
    )
}

internal fun InstructionDto.toEntity(recipeId: String) = InstructionEntity(
    id = id,
    recipeId = recipeId,
    title = title,
    summary = summary,
    text = text,
    durationSeconds = durationSeconds,
)

internal fun NoteDto.toEntity(recipeId: String) = NoteEntity(
    id = 0,
    title = title,
    text = text,
    recipeId = recipeId
)

internal fun CommentDto.toEntityWithRelations() = CommentWithRelations(
    comment = this.toEntity(),
    user = user.toEntity()
)

internal fun CommentDto.toEntity() = CommentEntity(
    id = id,
    recipeId = recipeId,
    text = text,
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt),
    userId = userId
)

internal fun UserDto.toEntity() = UserEntity(
    id = id,
    username = username?.takeIf { it.isNotBlank() } ?: email,
    admin = admin,
    fullName = fullName.orEmpty(),
    email = email,
    authMethod = authMethod,
    groupName = group,
    householdName = household,
    canInvite = canInvite,
    canManage = canManage,
    canManageHousehold = canManageHousehold,
    canOrganize = canOrganize,
)
/**
 * Mealie's list and detail responses often leave the human-readable time strings null and only
 * fill the `*Seconds` fields. Renders them as "25 min" / "1 hr 30 min" (the abbreviation used by
 * the domain mappers).
 */
internal fun formatSeconds(seconds: Int?): String? {
    if (seconds == null || seconds <= 0) return null
    val totalMinutes = (seconds + 30) / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "$minutes min"
        minutes == 0 -> "$hours hr"
        else -> "$hours hr $minutes min"
    }
}
