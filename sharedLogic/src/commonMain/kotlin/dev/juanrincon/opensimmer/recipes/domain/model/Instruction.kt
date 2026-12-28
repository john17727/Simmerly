package dev.juanrincon.opensimmer.recipes.domain.model

data class Instruction(
    val id: String,
    val title: String,
    val summary: String,
    val text: String,
    val images: List<String> = emptyList(),
    val associatedIngredients: List<Ingredient>,
    /** The cook-mode timer set on the step, when there is one. */
    val durationSeconds: Int? = null,
)
