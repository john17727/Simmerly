package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.HouseholdPreferences
import kotlinx.datetime.DayOfWeek
import kotlin.time.Instant

/** The on/off household preferences, in the order Household settings shows them. */
enum class HouseholdSwitch {
    PrivateHousehold,
    LockRecipeEdits,
    RecipePublic,
    ShowNutrition,
    ShowAssets,
    LandscapeView,
    DisableComments,
}

/** A change Mealie refused or never got, kept so the snackbar can say what went back and retry it. */
sealed interface HouseholdChange {
    data class Toggle(val switch: HouseholdSwitch, val on: Boolean) : HouseholdChange

    data class WeekStart(val day: DayOfWeek, val previous: DayOfWeek) : HouseholdChange
}

data class RenameDialog(val name: String, val saving: Boolean = false, val failed: Boolean = false)

data class HouseholdSettingsState(
    /** False until the household has been loaded once (from the cache or the server). */
    val loaded: Boolean = false,
    val name: String = "",
    val groupName: String = "",
    val memberCount: Int = 0,
    val preferences: HouseholdPreferences = HouseholdPreferences(),
    /** "Manage household": may change the preferences. */
    val canManage: Boolean = false,
    /** Only admins can rename a household in Mealie. */
    val isAdmin: Boolean = false,
    val isOffline: Boolean = false,
    val syncedAt: Instant? = null,
    val weekPickerOpen: Boolean = false,
    val renameDialog: RenameDialog? = null,
    val failedChange: HouseholdChange? = null,
) {
    val canEdit: Boolean get() = canManage && !isOffline && loaded
    val canRename: Boolean get() = isAdmin && !isOffline && loaded

    /** Private households can't hold public recipes, so the default reads off and can't be changed. */
    val publicLockedByPrivate: Boolean get() = preferences.privateHousehold

    fun isOn(switch: HouseholdSwitch): Boolean = preferences.isOn(switch)
}

internal fun HouseholdPreferences.isOn(switch: HouseholdSwitch): Boolean = when (switch) {
    HouseholdSwitch.PrivateHousehold -> privateHousehold
    HouseholdSwitch.LockRecipeEdits -> lockRecipeEdits
    HouseholdSwitch.RecipePublic -> recipePublic && !privateHousehold
    HouseholdSwitch.ShowNutrition -> recipeShowNutrition
    HouseholdSwitch.ShowAssets -> recipeShowAssets
    HouseholdSwitch.LandscapeView -> recipeLandscapeView
    HouseholdSwitch.DisableComments -> recipeDisableComments
}

internal fun HouseholdPreferences.with(switch: HouseholdSwitch, on: Boolean): HouseholdPreferences = when (switch) {
    HouseholdSwitch.PrivateHousehold -> copy(privateHousehold = on)
    HouseholdSwitch.LockRecipeEdits -> copy(lockRecipeEdits = on)
    HouseholdSwitch.RecipePublic -> copy(recipePublic = on)
    HouseholdSwitch.ShowNutrition -> copy(recipeShowNutrition = on)
    HouseholdSwitch.ShowAssets -> copy(recipeShowAssets = on)
    HouseholdSwitch.LandscapeView -> copy(recipeLandscapeView = on)
    HouseholdSwitch.DisableComments -> copy(recipeDisableComments = on)
}

sealed interface HouseholdSettingsIntent {
    /** The two-pane layout keeps the ViewModel between openings, so each opening refreshes. */
    data object Opened : HouseholdSettingsIntent

    data class Toggled(val switch: HouseholdSwitch, val on: Boolean) : HouseholdSettingsIntent

    data object WeekPickerOpened : HouseholdSettingsIntent
    data object WeekPickerDismissed : HouseholdSettingsIntent
    data class WeekStartPicked(val day: DayOfWeek) : HouseholdSettingsIntent

    data object RenameClicked : HouseholdSettingsIntent
    data class RenameChanged(val name: String) : HouseholdSettingsIntent
    data object RenameConfirmed : HouseholdSettingsIntent
    data object RenameDismissed : HouseholdSettingsIntent

    data object RetryClicked : HouseholdSettingsIntent
    data object FailureShown : HouseholdSettingsIntent
}
