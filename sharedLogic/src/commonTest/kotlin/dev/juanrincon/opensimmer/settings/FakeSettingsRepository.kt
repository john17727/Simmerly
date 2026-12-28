package dev.juanrincon.opensimmer.settings

import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.CookReminder
import dev.juanrincon.opensimmer.settings.domain.MealReminder
import dev.juanrincon.opensimmer.settings.domain.PlanReminder
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.MealPlanStart
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.UnitStyle
import dev.juanrincon.opensimmer.settings.domain.RecipeTextSize
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.ShoppingStart
import dev.juanrincon.opensimmer.settings.domain.StartScreen
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: DeviceSettings = DeviceSettings()) : SettingsRepository {
    val current = MutableStateFlow(initial)

    override fun observe(): Flow<DeviceSettings> = current

    override suspend fun setThemeMode(value: ThemeMode) = current.update { it.copy(themeMode = value) }
    override suspend fun setPureBlack(value: Boolean) = current.update { it.copy(pureBlack = value) }
    override suspend fun setDynamicColor(value: Boolean) = current.update { it.copy(dynamicColor = value) }
    override suspend fun setAccent(value: AccentColor) = current.update { it.copy(accent = value) }
    override suspend fun setRecipeTextSize(value: RecipeTextSize) =
        current.update { it.copy(recipeTextSize = value) }
    override suspend fun setKeepScreenOn(value: Boolean) = current.update { it.copy(keepScreenOn = value) }
    override suspend fun setCheckedToBottom(value: Boolean) = current.update { it.copy(checkedToBottom = value) }
    override suspend fun setHaptics(value: Boolean) = current.update { it.copy(haptics = value) }
    override suspend fun setDismissedUpdateVersion(value: String) =
        current.update { it.copy(dismissedUpdateVersion = value) }
    override suspend fun setStartScreen(value: StartScreen) = current.update { it.copy(startScreen = value) }
    override suspend fun setMealPlanStart(value: MealPlanStart) = current.update { it.copy(mealPlanStart = value) }
    override suspend fun setShoppingStart(value: ShoppingStart) = current.update { it.copy(shoppingStart = value) }
    override suspend fun setNumberStyle(value: NumberStyle) =
        current.update { it.copy(amountFormat = it.amountFormat.copy(numbers = value)) }
    override suspend fun setUnitStyle(value: UnitStyle) =
        current.update { it.copy(amountFormat = it.amountFormat.copy(units = value)) }
    override suspend fun setRoundWhenScaled(value: Boolean) =
        current.update { it.copy(amountFormat = it.amountFormat.copy(roundWhenScaled = value)) }
    override suspend fun setMealReminder(value: MealReminder) =
        current.update { it.copy(reminders = it.reminders.copy(meal = value)) }
    override suspend fun setCookReminder(value: CookReminder) =
        current.update { it.copy(reminders = it.reminders.copy(cook = value)) }
    override suspend fun setPlanReminder(value: PlanReminder) =
        current.update { it.copy(reminders = it.reminders.copy(plan = value)) }
    override suspend fun setOfflineKeep(value: OfflineKeep) =
        current.update { it.copy(offline = it.offline.copy(keep = value)) }
    override suspend fun setOfflinePhotos(value: OfflinePhotos) =
        current.update { it.copy(offline = it.offline.copy(photos = value)) }
    override suspend fun setOfflineWifiOnly(value: Boolean) =
        current.update { it.copy(offline = it.offline.copy(wifiOnly = value)) }
    override suspend fun setPrintPhoto(value: Boolean) = current.update { it.copy(printPhoto = value) }
}
