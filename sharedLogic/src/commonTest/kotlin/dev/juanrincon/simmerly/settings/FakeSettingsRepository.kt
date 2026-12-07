package dev.juanrincon.simmerly.settings

import dev.juanrincon.simmerly.settings.domain.AccentColor
import dev.juanrincon.simmerly.settings.domain.DeviceSettings
import dev.juanrincon.simmerly.settings.domain.MealPlanStart
import dev.juanrincon.simmerly.settings.domain.RecipeTextSize
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import dev.juanrincon.simmerly.settings.domain.ShoppingStart
import dev.juanrincon.simmerly.settings.domain.StartScreen
import dev.juanrincon.simmerly.settings.domain.ThemeMode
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
    override suspend fun setWifiOnlyPhotos(value: Boolean) = current.update { it.copy(wifiOnlyPhotos = value) }
    override suspend fun setHaptics(value: Boolean) = current.update { it.copy(haptics = value) }
    override suspend fun setDismissedUpdateVersion(value: String) =
        current.update { it.copy(dismissedUpdateVersion = value) }
    override suspend fun setStartScreen(value: StartScreen) = current.update { it.copy(startScreen = value) }
    override suspend fun setMealPlanStart(value: MealPlanStart) = current.update { it.copy(mealPlanStart = value) }
    override suspend fun setShoppingStart(value: ShoppingStart) = current.update { it.copy(shoppingStart = value) }
}
