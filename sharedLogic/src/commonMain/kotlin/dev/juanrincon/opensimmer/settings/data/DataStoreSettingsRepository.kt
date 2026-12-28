package dev.juanrincon.opensimmer.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.CookReminder
import dev.juanrincon.opensimmer.settings.domain.MealReminder
import dev.juanrincon.opensimmer.settings.domain.PlanReminder
import dev.juanrincon.opensimmer.settings.domain.ReminderSettings
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.UnitStyle
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import dev.juanrincon.opensimmer.settings.domain.MealPlanStart
import dev.juanrincon.opensimmer.settings.domain.RecipeTextSize
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.ShoppingStart
import dev.juanrincon.opensimmer.settings.domain.StartScreen
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalTime

/**
 * Device-only settings in the shared preferences DataStore. Survives sign-out on purpose, except
 * for what describes the server ([reset]).
 */
internal class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository, ResettableCache {

    private val themeMode = stringPreferencesKey("settings_theme_mode")
    private val pureBlack = booleanPreferencesKey("settings_pure_black")
    private val dynamicColor = booleanPreferencesKey("settings_dynamic_color")
    private val accent = stringPreferencesKey("settings_accent")
    private val recipeTextSize = stringPreferencesKey("settings_recipe_text_size")
    private val keepScreenOn = booleanPreferencesKey("settings_keep_screen_on")
    private val checkedToBottom = booleanPreferencesKey("settings_checked_to_bottom")
    private val haptics = booleanPreferencesKey("settings_haptics")
    private val dismissedUpdate = stringPreferencesKey("settings_dismissed_update_version")
    private val startScreen = stringPreferencesKey("settings_start_screen")
    private val mealPlanStart = stringPreferencesKey("settings_meal_plan_start")
    private val shoppingStart = stringPreferencesKey("settings_shopping_start")
    private val amountNumbers = stringPreferencesKey("settings_amount_numbers")
    private val amountUnits = stringPreferencesKey("settings_amount_units")
    private val amountRound = booleanPreferencesKey("settings_amount_round")
    private val mealOn = booleanPreferencesKey("settings_reminder_meal_on")
    private val mealTime = intPreferencesKey("settings_reminder_meal_time")
    private val mealType = stringPreferencesKey("settings_reminder_meal_type")
    private val mealNudge = booleanPreferencesKey("settings_reminder_meal_nudge")
    private val cookOn = booleanPreferencesKey("settings_reminder_cook_on")
    private val cookReadyBy = intPreferencesKey("settings_reminder_cook_ready_by")
    private val planOn = booleanPreferencesKey("settings_reminder_plan_on")
    private val planDay = stringPreferencesKey("settings_reminder_plan_day")
    private val planTime = intPreferencesKey("settings_reminder_plan_time")
    private val offlineKeep = stringPreferencesKey("settings_offline_keep")
    private val offlinePhotos = stringPreferencesKey("settings_offline_photos")
    private val offlineWifiOnly = booleanPreferencesKey("settings_offline_wifi_only")
    private val printPhoto = booleanPreferencesKey("settings_print_photo")

    override fun observe(): Flow<DeviceSettings> = store.data.map { p ->
        val defaults = DeviceSettings()
        DeviceSettings(
            themeMode = p[themeMode].toEnum(defaults.themeMode),
            pureBlack = p[pureBlack] ?: defaults.pureBlack,
            dynamicColor = p[dynamicColor] ?: defaults.dynamicColor,
            accent = p[accent].toEnum(defaults.accent),
            recipeTextSize = p[recipeTextSize].toEnum(defaults.recipeTextSize),
            keepScreenOn = p[keepScreenOn] ?: defaults.keepScreenOn,
            checkedToBottom = p[checkedToBottom] ?: defaults.checkedToBottom,
            haptics = p[haptics] ?: defaults.haptics,
            dismissedUpdateVersion = p[dismissedUpdate],
            startScreen = p[startScreen].toEnum(defaults.startScreen),
            mealPlanStart = p[mealPlanStart].toEnum(defaults.mealPlanStart),
            shoppingStart = p[shoppingStart].toEnum(defaults.shoppingStart),
            amountFormat = AmountFormat(
                numbers = p[amountNumbers].toEnum(defaults.amountFormat.numbers),
                units = p[amountUnits].toEnum(defaults.amountFormat.units),
                roundWhenScaled = p[amountRound] ?: defaults.amountFormat.roundWhenScaled,
            ),
            reminders = defaults.reminders.let { d ->
                ReminderSettings(
                    meal = MealReminder(
                        enabled = p[mealOn] ?: d.meal.enabled,
                        time = p[mealTime].toTime(d.meal.time),
                        meal = p[mealType].toEnum(d.meal.meal).takeIf { it.isMainMeal } ?: d.meal.meal,
                        nudgeWhenEmpty = p[mealNudge] ?: d.meal.nudgeWhenEmpty,
                    ),
                    cook = CookReminder(
                        enabled = p[cookOn] ?: d.cook.enabled,
                        readyBy = p[cookReadyBy].toTime(d.cook.readyBy),
                    ),
                    plan = PlanReminder(
                        enabled = p[planOn] ?: d.plan.enabled,
                        day = p[planDay].toEnum(d.plan.day),
                        time = p[planTime].toTime(d.plan.time),
                    ),
                )
            },
            offline = OfflineSettings(
                keep = p[offlineKeep].toEnum(defaults.offline.keep),
                photos = p[offlinePhotos].toEnum(defaults.offline.photos),
                wifiOnly = p[offlineWifiOnly] ?: defaults.offline.wifiOnly,
            ),
            printPhoto = p[printPhoto] ?: defaults.printPhoto,
        )
    }.distinctUntilChanged()

    /** Sign-out and switching servers: a dismissed update belongs to the server it was offered by. */
    override suspend fun reset() {
        store.edit { it.remove(dismissedUpdate) }
    }

    override suspend fun setThemeMode(value: ThemeMode) = set(themeMode, value.name)
    override suspend fun setPureBlack(value: Boolean) = set(pureBlack, value)
    override suspend fun setDynamicColor(value: Boolean) = set(dynamicColor, value)
    override suspend fun setAccent(value: AccentColor) = set(accent, value.name)
    override suspend fun setRecipeTextSize(value: RecipeTextSize) = set(recipeTextSize, value.name)
    override suspend fun setKeepScreenOn(value: Boolean) = set(keepScreenOn, value)
    override suspend fun setCheckedToBottom(value: Boolean) = set(checkedToBottom, value)
    override suspend fun setHaptics(value: Boolean) = set(haptics, value)
    override suspend fun setDismissedUpdateVersion(value: String) = set(dismissedUpdate, value)
    override suspend fun setStartScreen(value: StartScreen) = set(startScreen, value.name)
    override suspend fun setMealPlanStart(value: MealPlanStart) = set(mealPlanStart, value.name)
    override suspend fun setShoppingStart(value: ShoppingStart) = set(shoppingStart, value.name)
    override suspend fun setNumberStyle(value: NumberStyle) = set(amountNumbers, value.name)
    override suspend fun setUnitStyle(value: UnitStyle) = set(amountUnits, value.name)
    override suspend fun setRoundWhenScaled(value: Boolean) = set(amountRound, value)

    override suspend fun setMealReminder(value: MealReminder) {
        store.edit {
            it[mealOn] = value.enabled
            it[mealTime] = value.time.minuteOfDay()
            it[mealType] = value.meal.name
            it[mealNudge] = value.nudgeWhenEmpty
        }
    }

    override suspend fun setCookReminder(value: CookReminder) {
        store.edit {
            it[cookOn] = value.enabled
            it[cookReadyBy] = value.readyBy.minuteOfDay()
        }
    }

    override suspend fun setPlanReminder(value: PlanReminder) {
        store.edit {
            it[planOn] = value.enabled
            it[planDay] = value.day.name
            it[planTime] = value.time.minuteOfDay()
        }
    }

    override suspend fun setOfflineKeep(value: OfflineKeep) = set(offlineKeep, value.name)
    override suspend fun setOfflinePhotos(value: OfflinePhotos) = set(offlinePhotos, value.name)
    override suspend fun setOfflineWifiOnly(value: Boolean) = set(offlineWifiOnly, value)
    override suspend fun setPrintPhoto(value: Boolean) = set(printPhoto, value)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

private fun LocalTime.minuteOfDay(): Int = hour * 60 + minute

private fun Int?.toTime(default: LocalTime): LocalTime =
    if (this == null || this !in 0 until 24 * 60) default else LocalTime(this / 60, this % 60)
