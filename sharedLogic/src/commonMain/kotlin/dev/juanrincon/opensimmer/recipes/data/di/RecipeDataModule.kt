package dev.juanrincon.opensimmer.recipes.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.recipes.data.query.DataStoreShortcutsRepository
import dev.juanrincon.opensimmer.recipes.data.query.DefaultOrganizerRepository
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutsRepository
import dev.juanrincon.opensimmer.recipes.data.query.DefaultRecipeQueryRepository
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerRepository
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQueryRepository
import dev.juanrincon.opensimmer.recipes.data.OpenSimmerRecipeRepository
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.recipes.share.data.DefaultRecipeShareRepository
import dev.juanrincon.opensimmer.recipes.share.data.remote.RecipeShareNetworkClient
import dev.juanrincon.opensimmer.recipes.share.domain.RecipeShareRepository
import org.koin.dsl.binds
import org.koin.dsl.module

internal val recipeDataModule = module {
    single<RecipeNetworkClient> { RecipeNetworkClient(get(qualifier = AuthClient)) }
    single { OpenSimmerRecipeRepository(get(), get(), get(), get(), get()) } binds arrayOf(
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