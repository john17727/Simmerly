package dev.juanrincon.opensimmer.mealplan.presentation.di

import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanAddViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanCartViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import kotlinx.datetime.LocalDate
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val mealPlanPresentationModule = module {
    // The date is an optional navigation argument: Compose passes the key's date, iOS none.
    viewModel { params -> MealPlanViewModel(get(), initialDate = params.getOrNull<LocalDate>()) }
    viewModel { [args: MealPlanAddArgs] -> MealPlanAddViewModel(args, get(), get()) }
    viewModel { [args: MealPlanCartArgs] -> MealPlanCartViewModel(args, get(), get(), get(), get()) }
}
