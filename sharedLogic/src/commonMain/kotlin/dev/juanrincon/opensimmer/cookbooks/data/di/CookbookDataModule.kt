package dev.juanrincon.opensimmer.cookbooks.data.di

import dev.juanrincon.opensimmer.cookbooks.data.DefaultCookbookRepository
import dev.juanrincon.opensimmer.cookbooks.data.remote.CookbookNetworkClient
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookRepository
import dev.juanrincon.opensimmer.core.di.AuthClient
import org.koin.dsl.module

internal val cookbookDataModule = module {
    single { CookbookNetworkClient(get(qualifier = AuthClient)) }
    single<CookbookRepository> { DefaultCookbookRepository(get(), get(), get(), get(), get()) }
}
