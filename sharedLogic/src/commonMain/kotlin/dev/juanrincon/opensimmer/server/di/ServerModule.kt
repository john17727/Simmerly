package dev.juanrincon.opensimmer.server.di

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.server.data.DefaultServerMaintenanceRepository
import dev.juanrincon.opensimmer.server.data.DefaultServerRepository
import dev.juanrincon.opensimmer.server.data.remote.ServerMaintenanceClient
import dev.juanrincon.opensimmer.server.domain.ServerMaintenanceRepository
import dev.juanrincon.opensimmer.server.presentation.ServerBackupsViewModel
import dev.juanrincon.opensimmer.server.presentation.ServerStorageViewModel
import dev.juanrincon.opensimmer.server.data.local.ServerDetailsDao
import dev.juanrincon.opensimmer.server.data.remote.ServerNetworkClient
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import dev.juanrincon.opensimmer.server.presentation.ServerDetailsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val serverModule = module {
    single { ServerNetworkClient(get(qualifier = AuthClient)) }
    single<ServerDetailsDao> { get<OpenSimmerDatabase>().serverDetailsDao() }
    single<ServerRepository> { DefaultServerRepository(get(), get()) }
    single { ServerMaintenanceClient(get(qualifier = AuthClient)) }
    single<ServerMaintenanceRepository> { DefaultServerMaintenanceRepository(get()) }
    viewModelOf(::ServerDetailsViewModel)
    viewModelOf(::ServerStorageViewModel)
    viewModelOf(::ServerBackupsViewModel)
}
