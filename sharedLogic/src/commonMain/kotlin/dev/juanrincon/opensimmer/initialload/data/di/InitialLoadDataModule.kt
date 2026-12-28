package dev.juanrincon.opensimmer.initialload.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.initialload.data.DefaultAuxiliaryRepository
import dev.juanrincon.opensimmer.initialload.data.DefaultUserRepository
import dev.juanrincon.opensimmer.initialload.data.remote.AuxiliaryNetworkClient
import dev.juanrincon.opensimmer.initialload.data.remote.UserNetworkClient
import dev.juanrincon.opensimmer.initialload.domain.AuxiliaryRepository
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import org.koin.dsl.module

internal val initialLoadDataModule = module {
    single<UserNetworkClient> { UserNetworkClient(get(qualifier = AuthClient)) }
    single<AuxiliaryNetworkClient> { AuxiliaryNetworkClient(get(qualifier = AuthClient)) }
    single<UserRepository> { DefaultUserRepository(get(), get(), get(), get(), get()) }
    single<AuxiliaryRepository> {
        DefaultAuxiliaryRepository(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    }
}
