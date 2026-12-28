package dev.juanrincon.opensimmer.shoppinglists.data.mappers

import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.recipes.data.remote.dto.LabelDto
import dev.juanrincon.opensimmer.recipes.domain.model.Ingredient
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.ParsedIngredientDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.ShoppingFoodDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.ShoppingListDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.ShoppingListItemDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.ShoppingUnitDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing.RecipeIngredientDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing.RecipeIngredientFoodDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing.RecipeIngredientUnitDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing.ShoppingListItemRecipeRefUpdateDto
import dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing.ShoppingListItemUpdateDto
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ItemRecipeRef
import dev.juanrincon.opensimmer.shoppinglists.domain.model.LinkedRecipe
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ParsedIngredient
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingFood
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingLabel
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingList
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingListItem
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingUnit

internal fun ShoppingListDto.toDomain(host: String?): ShoppingList = ShoppingList(
    id = id,
    name = name.orEmpty(),
    userId = userId,
    items = listItems.map { it.toDomain() },
    recipes = recipeReferences.map { ref ->
        LinkedRecipe(
            recipeId = ref.recipeId,
            name = ref.recipe.name.orEmpty(),
            slug = ref.recipe.slug,
            // Its key is added when the list is read: see ShoppingListStore.
            imageUrl = recipeImageUrl(host, ref.recipeId, imageKey = null),
            quantity = ref.recipeQuantity,
        )
    },
    labelOrder = labelSettings.sortedBy { it.position }.map { it.labelId },
)

internal fun ShoppingListItemDto.toDomain(): ShoppingListItem = ShoppingListItem(
    id = id,
    listId = shoppingListId,
    quantity = quantity,
    unit = unit?.toDomain(),
    food = food?.toDomain(),
    note = note.orEmpty(),
    display = display,
    checked = checked,
    position = position,
    labelId = labelId ?: label?.id,
    label = label?.toDomain(),
    recipeRefs = recipeReferences.map {
        ItemRecipeRef(
            id = it.id,
            recipeId = it.recipeId,
            quantity = it.recipeQuantity,
            scale = it.recipeScale,
            note = it.recipeNote,
        )
    },
)

internal fun ShoppingUnitDto.toDomain(): ShoppingUnit = ShoppingUnit(
    id = id,
    name = name,
    pluralName = pluralName,
    abbreviation = abbreviation,
    useAbbreviation = useAbbreviation,
)

internal fun ShoppingFoodDto.toDomain(): ShoppingFood = ShoppingFood(
    id = id,
    name = name,
    pluralName = pluralName,
    labelId = labelId ?: label?.id,
    labelName = label?.name,
)

internal fun ParsedIngredientDto.toDomain(): ParsedIngredient = with(ingredient) {
    ParsedIngredient(
        quantity = quantity,
        unit = unit?.id?.let { id ->
            ShoppingUnit(
                id = id,
                name = unit.name,
                pluralName = unit.pluralName,
                abbreviation = unit.abbreviation,
                useAbbreviation = unit.useAbbreviation,
            )
        },
        unitName = unit?.name,
        food = food?.id?.let { id ->
            ShoppingFood(
                id = id,
                name = food.name,
                pluralName = food.pluralName,
                labelId = food.labelId ?: food.label?.id,
                labelName = food.label?.name,
            )
        },
        foodName = food?.name,
        note = note.orEmpty(),
    )
}

internal fun LabelDto.toDomain(): ShoppingLabel = ShoppingLabel(id = id, name = name, color = color)

/**
 * The full update body for [this] item. [display] is sent empty when the item's food, unit,
 * quantity or note changed, so the server formats it afresh instead of keeping stale text.
 */
internal fun ShoppingListItem.toUpdateDto(display: String = this.display): ShoppingListItemUpdateDto =
    ShoppingListItemUpdateDto(
        id = id,
        shoppingListId = listId,
        quantity = quantity,
        unitId = unit?.id,
        foodId = food?.id,
        labelId = labelId,
        note = note,
        display = display,
        checked = checked,
        position = position,
        recipeReferences = recipeRefs.map {
            ShoppingListItemRecipeRefUpdateDto(
                id = it.id,
                shoppingListItemId = id,
                recipeId = it.recipeId,
                recipeQuantity = it.quantity,
                recipeScale = it.scale,
                recipeNote = it.note,
            )
        },
    )

internal fun Ingredient.toDto(): RecipeIngredientDto = RecipeIngredientDto(
    quantity = quantity,
    unit = unit?.let {
        RecipeIngredientUnitDto(
            id = it.id,
            name = it.name,
            pluralName = it.pluralName,
            abbreviation = it.abbreviation,
            pluralAbbreviation = it.pluralAbbreviation,
            useAbbreviation = it.useAbbreviation,
            fraction = it.fraction,
        )
    },
    food = food?.let {
        RecipeIngredientFoodDto(id = it.id, name = it.name, pluralName = it.pluralName, labelId = it.labelId)
    },
    note = note,
    display = display,
    title = title,
    originalText = originalText,
    referenceId = referenceId,
)
