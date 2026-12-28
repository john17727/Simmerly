package dev.juanrincon.opensimmer.recipes.edit.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.recipes.edit.data.DataStoreIngredientReaderPreference
import dev.juanrincon.opensimmer.recipes.edit.data.DefaultRecipeEditRepository
import dev.juanrincon.opensimmer.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReaderPreference
import dev.juanrincon.opensimmer.recipes.edit.domain.RecipeEditRepository
import org.koin.dsl.module

internal val recipeEditDataModule = module {
    single { RecipeEditNetworkClient(get(qualifier = AuthClient)) }
    single<IngredientReaderPreference> { DataStoreIngredientReaderPreference(get()) }
    single<RecipeEditRepository> { DefaultRecipeEditRepository(get(), get(), get(), get(), get(), get()) }
}
