package dev.juanrincon.simmerly.offline.di

import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.core.domain.ResettableCache
import dev.juanrincon.simmerly.offline.data.DefaultOfflineSource
import dev.juanrincon.simmerly.offline.data.OfflineRecipeSync
import dev.juanrincon.simmerly.offline.data.local.OfflineRecipeDao
import dev.juanrincon.simmerly.offline.domain.OfflineRecipes
import dev.juanrincon.simmerly.offline.domain.OfflineUsage
import dev.juanrincon.simmerly.offline.domain.OfflineSource
import dev.juanrincon.simmerly.offline.domain.OfflineSyncState
import org.koin.dsl.bind
import org.koin.dsl.module

/** Needs an [dev.juanrincon.simmerly.offline.data.OfflinePhotoStore] and an
 * [dev.juanrincon.simmerly.offline.domain.OfflineSyncScheduler] from the platform. */
val offlineModule = module {
    single<OfflineRecipeDao> { get<SimmerlyDatabase>().offlineRecipeDao() }
    single { OfflineSyncState() }
    single<OfflineSource> {
        DefaultOfflineSource(get(), get(), get(), get(), get(), get(qualifier = AuthClient), get<SimmerlyDatabase>().recipeDao())
    }
    single { OfflineRecipeSync(get(), get(), get(), get(), get(), get()) } bind ResettableCache::class
    single { OfflineRecipes(get(), get(), get(), get(), get(), get(), get(), get()) } bind OfflineUsage::class
}
