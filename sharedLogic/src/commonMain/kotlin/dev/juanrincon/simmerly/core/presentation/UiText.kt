package dev.juanrincon.simmerly.core.presentation

enum class StringKey {
    LoginFailed,
    SomethingWentWrong,
    UnreachableServerAddress,
    /** Args: provider name. */
    SsoFailed,
    Recipes,
    MealPlan,
    ShoppingList,
    Profile,
    ShoppingListLoadFailed,
    ShoppingListUpdateFailed,
    RecipeDeleteFailed,
    RecipeMadeToday,
    RecipeMadeFailed,
    RecipeMadeUndoFailed,
    RecipeDuplicateOffline,
    TimelineLoadFailed,
    TimelineSaveFailed,
    TimelineDeleteFailed,
    MealPlanLoadFailed,
    MealPlanSaveFailed,
    /** Args: entry title. */
    MealPlanRemoved,
    /** Args: meal ("dinner"), day ("today" or a weekday). */
    MealPlanMoved,
    /** Args: list name. */
    ItemAddedToList,
    /** Args: item count, list name. */
    ItemsAddedToList,
    /** Args: list name. */
    ListCreatedWithItem,
    /** Args: list name, item count. */
    ListCreatedWithItems,
}

sealed interface UiText {
    data class Dynamic(val text: String) : UiText
    data class Resource(val key: StringKey, val args: List<String> = emptyList()) : UiText
}
