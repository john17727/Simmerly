package dev.juanrincon.opensimmer.core.presentation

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
    CommentPostFailed,
    CookSaveFailed,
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

    // Lists
    /** Args: 2. */
    ListAnd,
    /** Args: 2. */
    ListOr,
    /** Args: 1. */
    SubstitutionOption,

    // Cookbooks
    CookbookPublic,
    /** Args: 1. */
    CookbookOtherHousehold,
    CookbookSetUpInMealie,
    CookbookCounting,
    /** Args: 2. */
    CookbookWouldHold,
    /** Args: 3. */
    CookbookWouldHoldNow,

    // Import
    ImportNoRecipeInPhotos,
    ImportNoRecipeInText,
    ImportNoRecipeInFile,
    ImportNoRecipeThere,
    ImportSiteUnreachable,
    ImportPhotosTooLarge,
    ImportTooLarge,
    ImportNotAllowed,
    ImportUnsupported,
    ImportLost,
    ImportServerUnreachable,
    /** Args: 1. */
    ImportServerSaid,
    ImportFailed,
    ImportSending,
    ImportReconnecting,
    ImportFinishing,

    // Filters
    /** Args: category name. */
    ShowingCategory,
    /** Args: tag name. */
    ShowingTagged,
    /** Args: cookbook name. */
    LeftCookbook,
    FilterAnyTime,
    FilterWithin15Minutes,
    FilterWithin30Minutes,
    FilterWithinAnHour,
    FilterOverAnHour,
    FilterAnyRating,
    FilterThreeStars,
    FilterFourStars,
    FilterFiveStars,
    FilterNeverMade,
    FilterNotInTheLastMonth,
    FilterCategories,
    FilterIngredients,
    FilterTags,
    FilterTools,
    FilterCategoryOne,
    FilterIngredientOne,
    FilterTagOne,
    FilterToolOne,
    FilterIngredientsHint,
    FilterToolsHint,
    SortDateAdded,
    SortName,
    SortRating,
    SortTotalTime,
    SortLastMade,
    SortLastEdited,
    SortRandom,
    SortNewestFirst,
    SortOldestFirst,
    SortAToZ,
    SortZToA,
    SortHighestFirst,
    SortLowestFirst,
    SortQuickestFirst,
    SortLongestFirst,
    SortLongestAgo,
    SortMostRecent,
    SortRecentlyEdited,
    SortLeastRecent,
    SortShuffled,
    SortMadeMostRecently,
    SortLongestSinceMade,
    ShortcutFavorites,
    ShortcutNotLately,
    ShortcutWhyPinned,
    ShortcutWhyStarter,
    ShortcutWhyLearned,
    ShortcutGoesAway,
    ShortcutPinned,
    ShortcutStarter,
    ShortcutLearned,
    /** Args: 1. */
    FilterRemove,
    /** Args: 1. */
    FilterRemoveAddedBy,
    FilterAddedByPerson,
    /** Args: 1. */
    FilterMatchAny,
    FilterShowRecipes,
    FilterNoRecipesMatch,
    SummaryRecipes,
    /** Args: 1. */
    SummaryCategoryRecipes,
    SummaryFavoriteRecipes,
    /** Args: 1. */
    SummaryFavoriteCategoryRecipes,
    /** Args: 1. */
    SummaryWith,
    /** Args: 1. */
    SummaryTagged,
    /** Args: 1. */
    SummaryUsing,
    SummaryOverAnHour,
    SummaryWithinAnHour,
    /** Args: 1. */
    SummaryWithinMinutes,
    SummaryRatedFive,
    /** Args: 1. */
    SummaryRatedAtLeast,
    SummaryNeverMade,
    SummaryNotMadeLately,
    /** Args: 1. */
    SummaryAddedBy,
    /** Args: 1. */
    SummaryPlain,
    /** Args: 2. */
    SummaryDetailed,
    MadeToday,
    MadeYesterday,

    // Recipes
    RecipeTabOverview,
    RecipeTabIngredients,
    RecipeTabInstructions,
    RecipeTabNotes,
    RecipeTabNutrition,
    /** Args: 1. */
    RecipeServing,
    /** Args: 1. */
    RecipeServings,
    /** Args: 1. */
    RecipeStepNumber,
    JustNow,
    NutritionCalories,
    NutritionCarbohydrates,
    NutritionCholesterol,
    NutritionFat,
    NutritionFiber,
    NutritionProtein,
    NutritionSaturatedFat,
    NutritionSodium,
    NutritionSugar,
    NutritionTransFat,
    NutritionUnsaturatedFat,
    /** Args: 1. */
    NutritionGrams,
    /** Args: 1. */
    NutritionMilligrams,
    /** Args: 1. */
    NutritionGramsShort,
    /** Args: 1. */
    NutritionMilligramsShort,
    ShareTextIngredients,
    ShareTextSteps,
    /** Args: 1. */
    ShareTextOriginal,
    ShareLinkCreatedToday,
    /** Args: 1. */
    ShareLinkCreatedOn,
    PrintServes,
    PrintPrep,
    PrintCook,
    PrintTotal,

    // Times and timers
    /** Args: 1. */
    DurationMinutes,
    /** Args: 1. */
    DurationHours,
    /** Args: 2. */
    DurationHoursMinutes,
    /** Args: 1. */
    DurationSeconds,
    /** Args: 2. */
    DurationMinutesSeconds,
    TimerDefaultName,
    TimerFinishedTitle,

    // Meal plan and reminders
    MealBreakfastInline,
    MealLunchInline,
    MealDinnerInline,
    MealSideInline,
    MealSnackInline,
    MealDrinkInline,
    MealDessertInline,
    TodayInline,
    /** Args: 1. */
    CartItemFor,
    ReminderEmptyBreakfastTitle,
    ReminderEmptyLunchTitle,
    ReminderEmptyDinnerTitle,
    ReminderEmptyBreakfastBody,
    ReminderEmptyLunchBody,
    ReminderEmptyDinnerBody,
    /** Args: 1. */
    ReminderBreakfastTitle,
    /** Args: 1. */
    ReminderLunchTitle,
    /** Args: 1. */
    ReminderDinnerTitle,
    /** Args: 2. */
    ReminderMoreMeals,
    /** Args: 1. */
    ReminderReadyIn,
    /** Args: 1. */
    ReminderServes,
    /** Args: 1. */
    ReminderAlsoPlanned,
    ReminderPlannedBreakfast,
    ReminderPlannedLunch,
    ReminderPlannedDinner,
    ReminderCookTitle,
    /** Args: 3. */
    ReminderCookBody,
    ReminderPlanTitle,
    ReminderPlanEmpty,
    ReminderPlanFull,
    /** Args: 1. */
    ReminderPlanSoFar,

    // Profile, sign-in and licenses
    ProfileErrorServer,
    ProfileErrorNoConnection,
    ProfileErrorTimedOut,
    ProfileErrorSignedOut,
    ProfileErrorUnexpected,
    SingleSignOn,
    LicenseUsedForIcons,
    LicenseUsedForBodyText,
    LicenseUsedForHeadings,
}

/** Text that depends on a count, which is also its only argument. */
enum class PluralKey {
    RecipeCount,
    CategoryCount,
    IngredientCount,
    TagCount,
    ToolCount,
    ShowRecipeCount,
    MadeDaysAgo,
    MadeWeeksAgo,
    MadeMonthsAgo,
    MinutesAgo,
    HoursAgo,
    DaysAgo,
    WeeksAgo,
}

/**
 * Text for the UI to resolve: Compose in `UiTextResolver.kt`, SwiftUI in `UiText+Localized.swift`.
 * Every key has a string in both `strings.xml` and `Localizable.xcstrings`, under its name in
 * snake_case.
 */
sealed interface UiText {
    data class Dynamic(val text: String) : UiText
    data class Resource(val key: StringKey, val args: List<UiText> = emptyList()) : UiText
    data class Plural(val key: PluralKey, val count: Int) : UiText
    data class Joined(val parts: List<UiText>, val separator: String) : UiText
}

/** [key]'s text with [args] filled in: a [UiText] is resolved too, anything else is shown as it is. */
internal fun uiText(key: StringKey, vararg args: Any): UiText =
    UiText.Resource(key, args.map { it as? UiText ?: UiText.Dynamic(it.toString()) })

internal fun String.asUiText(): UiText = UiText.Dynamic(this)

internal fun List<UiText>.joined(separator: String): UiText = singleOrNull() ?: UiText.Joined(this, separator)

/** "a", "a and b", "a, b and c", or the same with "or". */
internal fun List<String>.joinedWords(all: Boolean): UiText = when (size) {
    0 -> UiText.Dynamic("")
    1 -> single().asUiText()
    else -> uiText(if (all) StringKey.ListAnd else StringKey.ListOr, dropLast(1).joinToString(", "), last())
}

/** The name of the key's string in `strings.xml` and `Localizable.xcstrings`: `SsoFailed` is `sso_failed`. */
internal val Enum<*>.resourceName: String
    get() = name.replace(WORD_START, "_").lowercase()

private val WORD_START = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[a-z])(?=[0-9])|(?<=[A-Z])(?=[A-Z][a-z])")
