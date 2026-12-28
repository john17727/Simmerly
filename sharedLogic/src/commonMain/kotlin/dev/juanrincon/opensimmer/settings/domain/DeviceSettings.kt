package dev.juanrincon.opensimmer.settings.domain

import dev.juanrincon.opensimmer.mealplan.domain.MealType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

enum class ThemeMode { System, Light, Dark }

enum class AccentColor { Coral, Sage, Ocean, Plum, Saffron }

/** Scale applied to ingredient and step text only; the rest of the app follows system font size. */
enum class RecipeTextSize(val scale: Float) {
    Small(0.9f),
    Default(1f),
    Large(1.15f),
    ExtraLarge(1.3f),
}

/** What OpenSimmer opens to. */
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

/** "What's for dinner": a daily heads-up about the planned [meal]. */
data class MealReminder(
    val enabled: Boolean = false,
    val time: LocalTime = LocalTime(16, 0),
    /** Breakfast, lunch or dinner only. */
    val meal: MealType = MealType.Dinner,
    /** Days with nothing planned get a nudge instead of staying quiet. */
    val nudgeWhenEmpty: Boolean = true,
)

/** "Time to start cooking": fires the longest dinner recipe's total time before [readyBy]. */
data class CookReminder(
    val enabled: Boolean = false,
    val readyBy: LocalTime = LocalTime(18, 30),
)

/** "Plan next week": weekly on [day] at [time]. */
data class PlanReminder(
    val enabled: Boolean = false,
    val day: DayOfWeek = DayOfWeek.SUNDAY,
    val time: LocalTime = LocalTime(10, 0),
)

/** The Reminders setting. Scheduled on this device from the synced meal plan; all off by default. */
data class ReminderSettings(
    val meal: MealReminder = MealReminder(),
    val cook: CookReminder = CookReminder(),
    val plan: PlanReminder = PlanReminder(),
) {
    val anyEnabled: Boolean get() = meal.enabled || cook.enabled || plan.enabled
}

/** Which recipes are downloaded for use without a connection. */
enum class OfflineKeep {
    All,
    /** Planned this week and next, plus favorites. */
    PlannedAndFavorites,
    /** Nothing downloads in the background; recipes opened recently stay cached. */
    OnlyOpened,
}

/** Which version of each offline recipe's main photo is kept. */
enum class OfflinePhotos { Full, Smaller, None }

/** The Offline recipes setting. */
data class OfflineSettings(
    val keep: OfflineKeep = OfflineKeep.OnlyOpened,
    val photos: OfflinePhotos = OfflinePhotos.Full,
    /** Background downloads wait for an unmetered network. Ignored where that can't be told. */
    val wifiOnly: Boolean = true,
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
    val haptics: Boolean = true,
    val startScreen: StartScreen = StartScreen.Recipes,
    val mealPlanStart: MealPlanStart = MealPlanStart.Today,
    val shoppingStart: ShoppingStart = ShoppingStart.RecentList,
    val amountFormat: AmountFormat = AmountFormat(),
    val reminders: ReminderSettings = ReminderSettings(),
    val offline: OfflineSettings = OfflineSettings(),
    /** Whether a printed recipe has its photo: the last choice made when printing. */
    val printPhoto: Boolean = false,
    /** The server version whose "update available" prompt was dismissed, so it stays dismissed. */
    val dismissedUpdateVersion: String? = null,
)
