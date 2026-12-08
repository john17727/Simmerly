package dev.juanrincon.simmerly.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.simmerly.settings.domain.AccentColor
import dev.juanrincon.simmerly.settings.domain.AmountFormat
import dev.juanrincon.simmerly.settings.domain.NumberStyle
import dev.juanrincon.simmerly.settings.domain.UnitStyle
import dev.juanrincon.simmerly.settings.domain.DeviceSettings
import dev.juanrincon.simmerly.settings.domain.MealPlanStart
import dev.juanrincon.simmerly.settings.domain.RecipeTextSize
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import dev.juanrincon.simmerly.settings.domain.ShoppingStart
import dev.juanrincon.simmerly.settings.domain.StartScreen
import dev.juanrincon.simmerly.settings.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Device-only settings in the shared preferences DataStore. Survives sign-out on purpose. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {

    private val themeMode = stringPreferencesKey("settings_theme_mode")
    private val pureBlack = booleanPreferencesKey("settings_pure_black")
    private val dynamicColor = booleanPreferencesKey("settings_dynamic_color")
    private val accent = stringPreferencesKey("settings_accent")
    private val recipeTextSize = stringPreferencesKey("settings_recipe_text_size")
    private val keepScreenOn = booleanPreferencesKey("settings_keep_screen_on")
    private val checkedToBottom = booleanPreferencesKey("settings_checked_to_bottom")
    private val wifiOnlyPhotos = booleanPreferencesKey("settings_wifi_only_photos")
    private val haptics = booleanPreferencesKey("settings_haptics")
    private val dismissedUpdate = stringPreferencesKey("settings_dismissed_update_version")
    private val startScreen = stringPreferencesKey("settings_start_screen")
    private val mealPlanStart = stringPreferencesKey("settings_meal_plan_start")
    private val shoppingStart = stringPreferencesKey("settings_shopping_start")
    private val amountNumbers = stringPreferencesKey("settings_amount_numbers")
    private val amountUnits = stringPreferencesKey("settings_amount_units")
    private val amountRound = booleanPreferencesKey("settings_amount_round")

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
            wifiOnlyPhotos = p[wifiOnlyPhotos] ?: defaults.wifiOnlyPhotos,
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
        )
    }.distinctUntilChanged()

    override suspend fun setThemeMode(value: ThemeMode) = set(themeMode, value.name)
    override suspend fun setPureBlack(value: Boolean) = set(pureBlack, value)
    override suspend fun setDynamicColor(value: Boolean) = set(dynamicColor, value)
    override suspend fun setAccent(value: AccentColor) = set(accent, value.name)
    override suspend fun setRecipeTextSize(value: RecipeTextSize) = set(recipeTextSize, value.name)
    override suspend fun setKeepScreenOn(value: Boolean) = set(keepScreenOn, value)
    override suspend fun setCheckedToBottom(value: Boolean) = set(checkedToBottom, value)
    override suspend fun setWifiOnlyPhotos(value: Boolean) = set(wifiOnlyPhotos, value)
    override suspend fun setHaptics(value: Boolean) = set(haptics, value)
    override suspend fun setDismissedUpdateVersion(value: String) = set(dismissedUpdate, value)
    override suspend fun setStartScreen(value: StartScreen) = set(startScreen, value.name)
    override suspend fun setMealPlanStart(value: MealPlanStart) = set(mealPlanStart, value.name)
    override suspend fun setShoppingStart(value: ShoppingStart) = set(shoppingStart, value.name)
    override suspend fun setNumberStyle(value: NumberStyle) = set(amountNumbers, value.name)
    override suspend fun setUnitStyle(value: UnitStyle) = set(amountUnits, value.name)
    override suspend fun setRoundWhenScaled(value: Boolean) = set(amountRound, value)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default
