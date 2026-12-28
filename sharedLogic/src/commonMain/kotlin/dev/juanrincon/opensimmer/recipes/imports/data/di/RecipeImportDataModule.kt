package dev.juanrincon.opensimmer.recipes.imports.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.recipes.data.OpenSimmerRecipeRepository
import dev.juanrincon.opensimmer.recipes.imports.data.DataStoreImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.data.DefaultRecipeImporter
import dev.juanrincon.opensimmer.recipes.imports.data.remote.RecipeImportNetworkClient
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.share.SharedImportFiles
import org.koin.dsl.binds
import org.koin.dsl.module

internal val recipeImportDataModule = module {
    single { RecipeImportNetworkClient(get(qualifier = AuthClient)) }
    single {
        DefaultRecipeImporter(
            get(), get(), get<OpenSimmerRecipeRepository>(), get(), get(), get(),
            inbox = getOrNull<SharedImportFiles>(),
        )
    } binds arrayOf(RecipeImporter::class, ResettableCache::class)
    single<ImportPreferences> { DataStoreImportPreferences(get()) }
}
