package dev.juanrincon.opensimmer.offline.di

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.offline.data.DefaultOfflineSource
import dev.juanrincon.opensimmer.offline.data.OfflineRecipeSync
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeDao
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.offline.domain.OfflineUsage
import dev.juanrincon.opensimmer.offline.domain.OfflineSource
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncState
import org.koin.dsl.bind
import org.koin.dsl.module

/** Needs an [dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore] and an
 * [dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler] from the platform. */
val offlineModule = module {
    single<OfflineRecipeDao> { get<OpenSimmerDatabase>().offlineRecipeDao() }
    single { OfflineSyncState() }
    single<OfflineSource> {
        DefaultOfflineSource(get(), get(), get(), get(), get(), get(qualifier = AuthClient), get<OpenSimmerDatabase>().recipeDao())
    }
    single { OfflineRecipeSync(get(), get(), get(), get(), get(), get()) } bind ResettableCache::class
    single { OfflineRecipes(get(), get(), get(), get(), get(), get(), get(), get()) } bind OfflineUsage::class
}
