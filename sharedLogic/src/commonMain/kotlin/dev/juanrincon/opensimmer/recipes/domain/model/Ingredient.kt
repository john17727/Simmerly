package dev.juanrincon.opensimmer.recipes.domain.model

data class Ingredient(
    val quantity: Double?,
    val unit: Unit?,
    val food: Food?,
    val note: String?,
    val display: String,
    val title: String?,
    val originalText: String?,
    val referenceId: String,
    /** Null when the copy on this device was stored before the app read substitutions. */
    val substitutions: List<IngredientSubstitution>? = null,
    /** The name of the recipe this ingredient stands for, when it is one. Such a line has no food. */
    val linkedRecipe: String? = null,
)
