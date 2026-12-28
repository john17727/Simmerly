package dev.juanrincon.opensimmer.core.di

import dev.juanrincon.opensimmer.core.data.DefaultLocalDataCleaner
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.ImageCaches
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.core.data.local.getRoomDatabase
import dev.juanrincon.opensimmer.recipes.data.local.recipe.CategoryDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.IngredientDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.RecipeDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.TagDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.ToolDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UnitDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserRecipePreferenceDao
import org.koin.dsl.bind
import org.koin.dsl.module

val localModule = module {
    single<OpenSimmerDatabase> { getRoomDatabase(get()) }
    single<CacheMetadataDao> { get<OpenSimmerDatabase>().cacheMetadataDao() }
    single { Freshness(get()) }
    single { ImageCaches() } bind ResettableCache::class
    single<LocalDataCleaner> { DefaultLocalDataCleaner(get(), getAll<ResettableCache>()) }
    single<RecipeDao> { get<OpenSimmerDatabase>().recipeDao() }
    single<IngredientDao> { get<OpenSimmerDatabase>().ingredientDao() }
    single<UserDao> { get<OpenSimmerDatabase>().userDao() }
    single<TagDao> { get<OpenSimmerDatabase>().tagDao() }
    single<CategoryDao> { get<OpenSimmerDatabase>().categoryDao() }
    single<ToolDao> { get<OpenSimmerDatabase>().toolDao() }
    single<UnitDao> { get<OpenSimmerDatabase>().unitDao() }
    single<UserRecipePreferenceDao> { get<OpenSimmerDatabase>().userRecipePreferenceDao() }
}