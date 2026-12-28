package dev.juanrincon.opensimmer.settings.domain

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** The app's top-level tabs, as remembered for "Where I left off". */
enum class AppTab { Recipes, MealPlan, ShoppingList, Profile }

/** Where the app opens at launch. */
sealed interface StartDestination {
    data object Recipes : StartDestination
    data class Recipe(val recipeId: String) : StartDestination
    data class MealPlan(val date: LocalDate) : StartDestination
    data object ShoppingLists : StartDestination
    data class ShoppingList(val listId: String) : StartDestination
    data object Profile : StartDestination
}

/** What the user last had open on this device. */
data class LastScreen(
    val tab: AppTab?,
    /** The recipe open in the Recipes tab, if one was. */
    val recipeId: String?,
    /** The list open in the Shopping tab, if one was. */
    val openListId: String?,
    /** The last list opened at all, kept after it's closed: "Most recent list". */
    val recentListId: String?,
    val at: Instant?,
)

/** Remembers [LastScreen] on this device. */
interface LaunchMemory {
    suspend fun get(): LastScreen

    suspend fun setTab(tab: AppTab)

    suspend fun setOpenRecipe(recipeId: String?)

    /** Also makes a non-null [listId] the most recent list. */
    suspend fun setOpenList(listId: String?)

    /** Marks the user as active now, e.g. when the app goes to the background. */
    suspend fun touch()
}

/** Cached-data lookups the start screen needs, so it never opens something that's gone. */
interface StartChecks {
    suspend fun recipeExists(id: String): Boolean

    suspend fun listExists(id: String): Boolean

    /** The first day from [from] through [until] with something planned, or null. */
    suspend fun firstPlannedDay(from: LocalDate, until: LocalDate): LocalDate?
}
