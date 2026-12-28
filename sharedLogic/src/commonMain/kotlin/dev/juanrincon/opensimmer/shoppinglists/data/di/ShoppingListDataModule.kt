package dev.juanrincon.opensimmer.shoppinglists.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.shoppinglists.data.DefaultShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.data.local.ShoppingListStore
import dev.juanrincon.opensimmer.shoppinglists.data.remote.ShoppingListNetworkClient
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import org.koin.dsl.module

internal val shoppingListDataModule = module {
    single<ShoppingListNetworkClient> { ShoppingListNetworkClient(get(qualifier = AuthClient)) }
    single { ShoppingListStore(get(), get()) }
    single<ShoppingListRepository> { DefaultShoppingListRepository(get(), get(), get(), get()) }
}
