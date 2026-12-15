package dev.juanrincon.simmerly.auth.di

import dev.juanrincon.simmerly.auth.data.DataStorePendingSsoStore
import dev.juanrincon.simmerly.auth.data.DefaultAuthRepository
import dev.juanrincon.simmerly.auth.data.DefaultSessionDataStore
import dev.juanrincon.simmerly.auth.data.PendingSsoStore
import dev.juanrincon.simmerly.auth.data.createOAuthRedirectReceiver
import dev.juanrincon.simmerly.auth.data.network.AuthNetworkClient
import dev.juanrincon.simmerly.auth.domain.AuthRepository
import dev.juanrincon.simmerly.auth.domain.OAuthRedirectReceiver
import dev.juanrincon.simmerly.auth.domain.ServerSwitch
import dev.juanrincon.simmerly.auth.domain.SessionDataStore
import dev.juanrincon.simmerly.core.di.PublicClient
import dev.juanrincon.simmerly.navigation.auth.AuthNavigationViewModel
import org.koin.core.module.dsl.viewModelOf
import dev.juanrincon.simmerly.core.domain.ResettableCache
import org.koin.dsl.binds
import org.koin.dsl.module

val authModule = module {
    factory<AuthNetworkClient> { AuthNetworkClient(get(qualifier = PublicClient)) }
    factory<AuthRepository> { DefaultAuthRepository(get(), get(), get(), get(), get()) }
    single { ServerSwitch() }
    single<SessionDataStore> { DefaultSessionDataStore(get()) }
    single { DataStorePendingSsoStore(get()) } binds arrayOf(PendingSsoStore::class, ResettableCache::class)
    single<OAuthRedirectReceiver> { createOAuthRedirectReceiver() }
    viewModelOf(::AuthNavigationViewModel)
}
