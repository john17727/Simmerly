package dev.juanrincon.simmerly.recipes.data.di

import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.recipes.data.query.DataStoreShortcutsRepository
import dev.juanrincon.simmerly.recipes.data.query.DefaultOrganizerRepository
import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcutsRepository
import dev.juanrincon.simmerly.recipes.data.query.DefaultRecipeQueryRepository
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerRepository
import dev.juanrincon.simmerly.recipes.domain.query.RecipeQueryRepository
import dev.juanrincon.simmerly.recipes.data.SimmerlyRecipeRepository
import dev.juanrincon.simmerly.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.simmerly.recipes.domain.RecipeRepository
import dev.juanrincon.simmerly.core.domain.ResettableCache
import dev.juanrincon.simmerly.recipes.share.data.DefaultRecipeShareRepository
import dev.juanrincon.simmerly.recipes.share.data.remote.RecipeShareNetworkClient
import dev.juanrincon.simmerly.recipes.share.domain.RecipeShareRepository
import org.koin.dsl.binds
import org.koin.dsl.module

internal val recipeDataModule = module {
    single<RecipeNetworkClient> { RecipeNetworkClient(get(qualifier = AuthClient)) }
    single { SimmerlyRecipeRepository(get(), get(), get(), get(), get()) } binds arrayOf(
        RecipeRepository::class,
        ResettableCache::class,
    )
    single<RecipeQueryRepository> { DefaultRecipeQueryRepository(get(), get(), get(), get(), get()) }
    single<RecipeShortcutsRepository> { DataStoreShortcutsRepository(get(), get()) }
    single<RecipeShareRepository> {
        DefaultRecipeShareRepository(RecipeShareNetworkClient(get(qualifier = AuthClient)), get())
    }
    single<OrganizerRepository> { DefaultOrganizerRepository(get(), get(qualifier = AuthClient)) }
}