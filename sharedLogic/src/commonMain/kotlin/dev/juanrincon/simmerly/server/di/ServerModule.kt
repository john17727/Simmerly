package dev.juanrincon.simmerly.server.di

import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.server.data.DefaultServerMaintenanceRepository
import dev.juanrincon.simmerly.server.data.DefaultServerRepository
import dev.juanrincon.simmerly.server.data.remote.ServerMaintenanceClient
import dev.juanrincon.simmerly.server.domain.ServerMaintenanceRepository
import dev.juanrincon.simmerly.server.presentation.ServerBackupsViewModel
import dev.juanrincon.simmerly.server.presentation.ServerStorageViewModel
import dev.juanrincon.simmerly.server.data.local.ServerDetailsDao
import dev.juanrincon.simmerly.server.data.remote.ServerNetworkClient
import dev.juanrincon.simmerly.server.domain.ServerRepository
import dev.juanrincon.simmerly.server.presentation.ServerDetailsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val serverModule = module {
    single { ServerNetworkClient(get(qualifier = AuthClient)) }
    single<ServerDetailsDao> { get<SimmerlyDatabase>().serverDetailsDao() }
    single<ServerRepository> { DefaultServerRepository(get(), get()) }
    single { ServerMaintenanceClient(get(qualifier = AuthClient)) }
    single<ServerMaintenanceRepository> { DefaultServerMaintenanceRepository(get()) }
    viewModelOf(::ServerDetailsViewModel)
    viewModelOf(::ServerStorageViewModel)
    viewModelOf(::ServerBackupsViewModel)
}
