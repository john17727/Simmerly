package dev.juanrincon.simmerly.settings.domain

enum class ThemeMode { System, Light, Dark }

enum class AccentColor { Coral, Sage, Ocean, Plum, Saffron }

/** Scale applied to ingredient and step text only; the rest of the app follows system font size. */
enum class RecipeTextSize(val scale: Float) {
    Small(0.9f),
    Default(1f),
    Large(1.15f),
    ExtraLarge(1.3f),
}

/** What Simmerly opens to. */
enum class StartScreen { MealPlan, Recipes, ShoppingList, LastScreen }

/** Which day the meal plan opens on when it is the start screen. */
enum class MealPlanStart {
    Today,
    /** The first day with something planned; after 8 PM, starting from tomorrow. */
    NextPlannedMeal,
}

/** Where shopping opens when it is the start screen. */
enum class ShoppingStart {
    /** The last list opened on this device, or all lists if there isn't one. */
    RecentList,
    AllLists,
}

/** How amounts are written: "1½" or "1.5". Overrides each Mealie unit's own fraction flag. */
enum class NumberStyle { Fractions, Decimals }

/** How units are written: "tbsp", "tablespoons", or whatever each unit is set to on the server. */
enum class UnitStyle { Short, SpelledOut, SameAsMealie }

/** The Amounts setting. Only changes how amounts are shown; recipes on the server stay as they are. */
data class AmountFormat(
    val numbers: NumberStyle = NumberStyle.Fractions,
    val units: UnitStyle = UnitStyle.Short,
    /** Snap scaled amounts to easy kitchen measures (⅛, ¼, ⅓ …, or two decimals). */
    val roundWhenScaled: Boolean = true,
)

/** Settings saved on this device only; the Mealie server is never changed by these. */
data class DeviceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = true,
    val accent: AccentColor = AccentColor.Coral,
    val recipeTextSize: RecipeTextSize = RecipeTextSize.Default,
    val keepScreenOn: Boolean = true,
    val checkedToBottom: Boolean = true,
    val wifiOnlyPhotos: Boolean = true,
    val haptics: Boolean = true,
    val startScreen: StartScreen = StartScreen.Recipes,
    val mealPlanStart: MealPlanStart = MealPlanStart.Today,
    val shoppingStart: ShoppingStart = ShoppingStart.RecentList,
    val amountFormat: AmountFormat = AmountFormat(),
    /** The server version whose "update available" prompt was dismissed, so it stays dismissed. */
    val dismissedUpdateVersion: String? = null,
)
