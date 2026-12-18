package dev.juanrincon.simmerly.cookbooks.data.di

import dev.juanrincon.simmerly.cookbooks.data.DefaultCookbookRepository
import dev.juanrincon.simmerly.cookbooks.data.remote.CookbookNetworkClient
import dev.juanrincon.simmerly.cookbooks.domain.CookbookRepository
import dev.juanrincon.simmerly.core.di.AuthClient
import org.koin.dsl.module

internal val cookbookDataModule = module {
    single { CookbookNetworkClient(get(qualifier = AuthClient)) }
    single<CookbookRepository> { DefaultCookbookRepository(get(), get(), get(), get(), get()) }
}
