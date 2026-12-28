package dev.juanrincon.opensimmer.auth.di

import dev.juanrincon.opensimmer.auth.data.DataStorePendingSsoStore
import dev.juanrincon.opensimmer.auth.data.DefaultAuthRepository
import dev.juanrincon.opensimmer.auth.data.DefaultSessionDataStore
import dev.juanrincon.opensimmer.auth.data.PendingSsoStore
import dev.juanrincon.opensimmer.auth.data.createOAuthRedirectReceiver
import dev.juanrincon.opensimmer.auth.data.network.AuthNetworkClient
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.OAuthRedirectReceiver
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.di.PublicClient
import dev.juanrincon.opensimmer.navigation.auth.AuthNavigationViewModel
import org.koin.core.module.dsl.viewModelOf
import dev.juanrincon.opensimmer.core.domain.ResettableCache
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
