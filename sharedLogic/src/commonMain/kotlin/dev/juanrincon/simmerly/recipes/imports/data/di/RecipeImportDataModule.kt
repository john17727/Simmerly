package dev.juanrincon.simmerly.recipes.imports.data.di

import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.core.domain.ResettableCache
import dev.juanrincon.simmerly.recipes.data.SimmerlyRecipeRepository
import dev.juanrincon.simmerly.recipes.imports.data.DataStoreImportPreferences
import dev.juanrincon.simmerly.recipes.imports.data.DefaultRecipeImporter
import dev.juanrincon.simmerly.recipes.imports.data.remote.RecipeImportNetworkClient
import dev.juanrincon.simmerly.recipes.imports.domain.ImportPreferences
import dev.juanrincon.simmerly.recipes.imports.domain.RecipeImporter
import dev.juanrincon.simmerly.share.SharedImportFiles
import org.koin.dsl.binds
import org.koin.dsl.module

internal val recipeImportDataModule = module {
    single { RecipeImportNetworkClient(get(qualifier = AuthClient)) }
    single {
        DefaultRecipeImporter(
            get(), get(), get<SimmerlyRecipeRepository>(), get(), get(), get(),
            inbox = getOrNull<SharedImportFiles>(),
        )
    } binds arrayOf(RecipeImporter::class, ResettableCache::class)
    single<ImportPreferences> { DataStoreImportPreferences(get()) }
}
