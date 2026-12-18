package dev.juanrincon.simmerly.recipes.data.mappers

import dev.juanrincon.simmerly.core.data.remote.RecipeImageSize
import dev.juanrincon.simmerly.core.data.remote.recipeImageUrl
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.CommentEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.FoodEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.IngredientEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.InstructionEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.NoteEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.NutritionEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.SettingsEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.ToolEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.UnitEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.entity.UserEntity
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.CommentWithRelations
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.IngredientWithRelations
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.InstructionWithRelations
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.ListRecipeWithTags
import dev.juanrincon.simmerly.recipes.data.local.recipe.model.RecipeDetailWithRelations
import dev.juanrincon.simmerly.recipes.data.remote.dto.SettingsDto
import dev.juanrincon.simmerly.recipes.domain.model.Category
import dev.juanrincon.simmerly.recipes.domain.model.Comment
import dev.juanrincon.simmerly.recipes.domain.model.Food
import dev.juanrincon.simmerly.recipes.domain.model.Ingredient
import dev.juanrincon.simmerly.recipes.domain.model.Instruction
import dev.juanrincon.simmerly.recipes.domain.model.Note
import dev.juanrincon.simmerly.recipes.domain.model.Nutrition
import dev.juanrincon.simmerly.recipes.domain.model.RecipeDetail
import dev.juanrincon.simmerly.recipes.domain.model.RecipeSummary
import dev.juanrincon.simmerly.recipes.domain.model.Settings
import dev.juanrincon.simmerly.recipes.domain.model.Tag
import dev.juanrincon.simmerly.recipes.domain.model.Tool
import dev.juanrincon.simmerly.recipes.domain.model.Unit
import dev.juanrincon.simmerly.recipes.domain.model.User
import dev.juanrincon.simmerly.recipes.domain.model.UserPermissions

internal fun RecipeEntity.toDomain(host: String?): RecipeSummary = RecipeSummary(
    id = id,
    name = name,
    image = createRecipeImageUrl(host, id, RecipeImageSize.Thumbnail),
    tags = listOf(),
    rating = rating,
    totalTime = abbreviateNullableTime(totalTime),
    prepTime = abbreviateNullableTime(prepTime),
    performTime = abbreviateNullableTime(performTime),
    description = description
)

internal fun ListRecipeWithTags.toDomain(host: String?, isFavorite: Boolean = false): RecipeSummary =
    RecipeSummary(
        id = recipe.id,
        name = recipe.name,
        image = createRecipeImageUrl(host, recipe.id, RecipeImageSize.Thumbnail),
        tags = tags.map { it.toDomain() },
        categories = categories.map { it.toDomain() },
        rating = recipe.rating,
        totalTime = abbreviateNullableTime(recipe.totalTime),
        prepTime = abbreviateNullableTime(recipe.prepTime),
        performTime = abbreviateNullableTime(recipe.performTime),
        description = recipe.description,
        isFavorite = isFavorite,
    )

internal fun FilterableRecipe.toDomain(host: String?, isFavorite: Boolean = false): RecipeSummary =
    ListRecipeWithTags(recipe, tags, categories).toDomain(host, isFavorite)

/**
 * @param userRating the logged-in user's personal rating for this recipe, from
 * `user_recipe_preferences` (the same table [isFavorite] already comes from). Wins over the
 * recipe's own aggregate `rating` when present, matching Mealie's own web UI — a recipe you
 * haven't rated still shows the aggregate, but rating it in Cook Mode updates what's shown here
 * immediately, with no refetch.
 */
internal fun RecipeDetailWithRelations.toDomain(
    host: String?,
    isFavorite: Boolean = false,
    userRating: Double? = null
): RecipeDetail =
    RecipeDetail(
        id = recipe.id,
        userId = recipe.userId,
        householdId = recipe.householdId,
        groupId = recipe.groupId,
        name = recipe.name,
        image = createRecipeImageUrl(host, recipe.id),
        servings = recipe.servings,
        recipeYieldQuantity = recipe.yieldQuantity,
        recipeYield = recipe.yield,
        totalTime = recipe.totalTime,
        prepTime = recipe.prepTime,
        performTime = recipe.performTime,
        description = recipe.description,
        categories = categories.map { it.toDomain() },
        tags = tags.map { it.toDomain() },
        tools = tools.map { it.toDomain() },
        rating = userRating ?: recipe.rating,
        originalUrl = recipe.originalUrl,
        dateAdded = recipe.dateAdded,
        dateUpdated = recipe.dateUpdated,
        createdAt = recipe.createdAt,
        updatedAt = recipe.updatedAt,
        lastMade = recipe.lastMade,
        ingredients = ingredients.map { it.toDomain() },
        instructions = instructions.map { it.toDomain(host) },
        nutrition = recipe.nutrition.toDomain(),
        settings = recipe.settings.toDomain(),
        assets = listOf(),
        notes = notes.map { it.toDomain() },
        comments = comments.map { it.toDomain(host) },
        isFavorite = isFavorite,
    )

internal fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    groupId = groupId,
    name = name
)

internal fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    groupId = groupId,
    name = name
)

internal fun ToolEntity.toDomain(): Tool = Tool(
    id = id,
    groupId = groupId,
    name = name
)

internal fun IngredientWithRelations.toDomain(): Ingredient = Ingredient(
    quantity = ingredient.quantity,
    unit = unit?.toDomain(),
    food = food?.toDomain(),
    note = ingredient.note,
    display = ingredient.display,
    title = ingredient.title,
    originalText = ingredient.originalText,
    referenceId = ingredient.id
)

internal fun UnitEntity.toDomain(): Unit = Unit(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    fraction = fraction,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun FoodEntity.toDomain(): Food = Food(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    labelId = labelId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun InstructionWithRelations.toDomain(host: String?): Instruction {
    val (text, images) = extractImages(instruction.text, host)
    return Instruction(
        id = instruction.id,
        title = instruction.title,
        summary = instruction.summary,
        text = text,
        images = images,
        associatedIngredients = ingredients.map { it.toDomain() }
    )
}

internal fun NutritionEntity.toDomain(): Nutrition = Nutrition(
    calories = calories,
    carbohydrateContent = carbohydrates,
    cholesterolContent = cholesterol,
    fatContent = fat,
    fiberContent = fiber,
    proteinContent = protein,
    saturatedFatContent = saturatedFat,
    sodiumContent = sodium,
    sugarContent = sugar,
    transFatContent = transFat,
    unsaturatedFatContent = unsaturatedFat
)

internal fun SettingsEntity.toDomain(): Settings = Settings(
    public = public ?: true,
    showNutrition = showNutrition ?: false,
    showAssets = showAssets ?: false,
    landscapeView = landscapeView ?: false,
    disableComments = disableComments ?: false,
    locked = locked ?: false
)

internal fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    text = text
)

internal fun CommentWithRelations.toDomain(host: String?): Comment = Comment(
    text = comment.text,
    id = comment.id,
    createdAt = comment.createdAt,
    updatedAt = comment.updatedAt,
    user = user.toDomain(host)
)

/** [cacheKey] is only known for the signed-in user; it makes a new photo replace a cached old one. */
internal fun UserEntity.toDomain(host: String?, cacheKey: String? = null): User = User(
    id = id,
    username = username,
    admin = admin,
    fullName = fullName,
    image = createUserImageUrl(host, id, cacheKey),
    email = email,
    authMethod = authMethod,
    groupName = groupName,
    householdName = householdName,
    permissions = UserPermissions(
        canInvite = canInvite,
        canManage = canManage,
        canManageHousehold = canManageHousehold,
        canOrganize = canOrganize,
    ),
)

internal fun RecipeDetail.toEntityWithRelations(): RecipeDetailWithRelations = RecipeDetailWithRelations(
    recipe = this.toEntity(),
    categories = categories.map { it.toEntity() },
    tags = tags.map { it.toEntity() },
    tools = tools.map { it.toEntity() },
    ingredients = ingredients.map { it.toEntityWithRelations(id) },
    instructions = instructions.map { it.toEntityWithRelations(this.id) },
    notes = notes.map { it.toEntity(this.id) },
    comments = comments.map { it.toEntityWithRelations(this.id) }
)

internal fun RecipeDetail.toEntity(): RecipeEntity = RecipeEntity(
    id = id,
    userId = userId,
    householdId = householdId,
    groupId = groupId,
    name = name,
    slug = "",
    image = image,
    servings = servings,
    yieldQuantity = recipeYieldQuantity,
    yield = recipeYield,
    totalTime = totalTime,
    prepTime = prepTime,
    performTime = performTime,
    description = description,
    rating = rating,
    originalUrl = originalUrl,
    dateAdded = dateAdded,
    dateUpdated = dateUpdated,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastMade = lastMade,
    nutrition = nutrition.toEntity(),
    settings = settings.toEntity()
)

internal fun Nutrition.toEntity(): NutritionEntity = NutritionEntity(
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

internal fun Settings.toEntity(): SettingsEntity = SettingsEntity(
    public = public,
    showNutrition = showNutrition,
    showAssets = showAssets,
    landscapeView = landscapeView,
    disableComments = disableComments,
    locked = locked
)

internal fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = ""
)

internal fun Tag.toEntity(): TagEntity = TagEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = ""
)

internal fun Tool.toEntity(): ToolEntity = ToolEntity(
    id = id,
    groupId = groupId,
    name = name,
    slug = ""
)

internal fun Ingredient.toEntityWithRelations(recipeId: String): IngredientWithRelations =
    IngredientWithRelations(
        ingredient = this.toEntity(recipeId),
        unit = unit?.toEntity(),
        food = food?.toEntity()
    )

internal fun Ingredient.toEntity(recipeId: String): IngredientEntity = IngredientEntity(
    id = referenceId,
    recipeId = recipeId,
    quantity = quantity,
    unitId = unit?.id,
    foodId = food?.id,
    note = note,
    display = display,
    title = title,
    originalText = originalText
)

internal fun Unit.toEntity(): UnitEntity = UnitEntity(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    fraction = fraction,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun Food.toEntity(): FoodEntity = FoodEntity(
    id = id,
    name = name,
    pluralName = pluralName,
    description = description,
    labelId = labelId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun Instruction.toEntityWithRelations(recipeId: String): InstructionWithRelations =
    InstructionWithRelations(
        instruction = this.toEntity(recipeId),
        ingredients = associatedIngredients.map { it.toEntityWithRelations(recipeId) }
    )

internal fun Instruction.toEntity(recipeId: String): InstructionEntity = InstructionEntity(
    id = id,
    recipeId = recipeId,
    title = title,
    summary = summary,
    text = text
)

internal fun Note.toEntity(recipeId: String): NoteEntity = NoteEntity(
    id = id,
    title = title,
    text = text,
    recipeId = recipeId
)

internal fun Comment.toEntityWithRelations(recipeId: String): CommentWithRelations = CommentWithRelations(
    comment = this.toEntity(recipeId),
    user = user.toEntity()
)

internal fun Comment.toEntity(recipeId: String): CommentEntity = CommentEntity(
    id = id,
    recipeId = recipeId,
    text = text,
    createdAt = createdAt,
    updatedAt = updatedAt,
    userId = user.id
)

internal fun User.toEntity(): UserEntity = UserEntity(
    id = id,
    username = username,
    admin = admin,
    fullName = fullName
)

internal fun Settings.toDto(): SettingsDto = SettingsDto(
    public = public,
    showNutrition = showNutrition,
    showAssets = showAssets,
    landscapeView = landscapeView,
    disableComments = disableComments,
    locked = locked
)


private fun createRecipeImageUrl(
    host: String?,
    id: String,
    size: RecipeImageSize = RecipeImageSize.Original,
): String = recipeImageUrl(host, id, size)

private val imgTagRegex =
    Regex("""<img\b[^>]*?\bsrc\s*=\s*(["'])(.*?)\1[^>]*>""", RegexOption.IGNORE_CASE)

/**
 * Splits the markdown [text] of an instruction into the text itself and the images embedded in it
 * as `<img>` tags, so the images can be rendered by the UI instead of the markdown renderer.
 *
 * Image sources are resolved against [host] when relative, since recipe assets are stored on the
 * server; sources that are already absolute (`http(s)://`, protocol-relative or `data:`) are kept
 * as they are. Sources that cannot be resolved, such as a relative one without a known host, are
 * dropped along with their tag.
 */
private fun extractImages(text: String, host: String?): Pair<String, List<String>> {
    if (!text.contains("<img", ignoreCase = true)) return text to emptyList()
    val images = mutableListOf<String>()
    val strippedText = imgTagRegex.replace(text) { match ->
        qualifyImageUrl(match.groupValues[2], host)?.let { images += it }
        ""
    }
    return strippedText.trim() to images
}

private fun qualifyImageUrl(src: String, host: String?): String? = when {
    src.isBlank() -> null
    src.startsWith("http://", ignoreCase = true) -> src
    src.startsWith("https://", ignoreCase = true) -> src
    src.startsWith("data:", ignoreCase = true) -> src
    src.startsWith("//") -> src
    host.isNullOrBlank() -> null
    src.startsWith("/") -> "${host.trimEnd('/')}$src"
    else -> "${host.trimEnd('/')}/$src"
}

internal fun createUserImageUrl(host: String?, id: String, cacheKey: String? = null): String {
    if (host == null) return ""
    val url = "$host/api/media/users/$id/profile.webp"
    return if (cacheKey.isNullOrBlank()) url else "$url?cacheKey=$cacheKey"
}

private fun abbreviateNullableTime(time: String?): String? = if (time != null) {
    abbreviateTime(time)
} else {
    null
}

private fun abbreviateTime(time: String): String = when {
    time.lowercase().contains("hour") -> time.replace("hour", "h")
    time.lowercase().contains("minute") -> time.replace("minutes", "min")
    else -> time
}