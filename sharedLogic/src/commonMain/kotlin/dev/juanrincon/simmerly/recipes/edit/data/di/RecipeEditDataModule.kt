package dev.juanrincon.simmerly.recipes.edit.data.di

import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.recipes.edit.data.DefaultRecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import org.koin.dsl.module

internal val recipeEditDataModule = module {
    single { RecipeEditNetworkClient(get(qualifier = AuthClient)) }
    single<RecipeEditRepository> { DefaultRecipeEditRepository(get(), get(), get(), get(), get(), get()) }
}
