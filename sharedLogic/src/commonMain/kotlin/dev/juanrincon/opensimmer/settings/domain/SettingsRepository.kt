package dev.juanrincon.opensimmer.settings.domain

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observe(): Flow<DeviceSettings>

    suspend fun setThemeMode(value: ThemeMode)
    suspend fun setPureBlack(value: Boolean)
    suspend fun setDynamicColor(value: Boolean)
    suspend fun setAccent(value: AccentColor)
    suspend fun setRecipeTextSize(value: RecipeTextSize)
    suspend fun setKeepScreenOn(value: Boolean)
    suspend fun setCheckedToBottom(value: Boolean)
    suspend fun setHaptics(value: Boolean)
    suspend fun setDismissedUpdateVersion(value: String)
    suspend fun setStartScreen(value: StartScreen)
    suspend fun setMealPlanStart(value: MealPlanStart)
    suspend fun setShoppingStart(value: ShoppingStart)
    suspend fun setNumberStyle(value: NumberStyle)
    suspend fun setUnitStyle(value: UnitStyle)
    suspend fun setRoundWhenScaled(value: Boolean)
    suspend fun setMealReminder(value: MealReminder)
    suspend fun setCookReminder(value: CookReminder)
    suspend fun setPlanReminder(value: PlanReminder)
    suspend fun setOfflineKeep(value: OfflineKeep)
    suspend fun setOfflinePhotos(value: OfflinePhotos)
    suspend fun setOfflineWifiOnly(value: Boolean)
    suspend fun setPrintPhoto(value: Boolean)
}
