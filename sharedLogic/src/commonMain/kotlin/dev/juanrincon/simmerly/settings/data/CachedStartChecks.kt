package dev.juanrincon.simmerly.settings.data

import dev.juanrincon.simmerly.mealplan.data.local.MealPlanEntryDao
import dev.juanrincon.simmerly.recipes.data.local.recipe.RecipeDao
import dev.juanrincon.simmerly.settings.domain.StartChecks
import dev.juanrincon.simmerly.shoppinglists.domain.ShoppingListRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** Answers from the local cache only, so working out the start screen never waits on the network. */
internal class CachedStartChecks(
    private val recipeDao: RecipeDao,
    private val shoppingLists: ShoppingListRepository,
    private val mealPlanDao: MealPlanEntryDao,
) : StartChecks {

    override suspend fun recipeExists(id: String): Boolean = recipeDao.existsById(id) > 0

    override suspend fun listExists(id: String): Boolean = shoppingLists.observeList(id).first() != null

    override suspend fun firstPlannedDay(from: LocalDate, until: LocalDate): LocalDate? =
        mealPlanDao.firstPlannedDay(from.toString(), until.toString())?.let(LocalDate::parse)
}
