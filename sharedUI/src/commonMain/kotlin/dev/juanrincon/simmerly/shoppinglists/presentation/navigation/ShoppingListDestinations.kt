package dev.juanrincon.simmerly.shoppinglists.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface ShoppingListDestinations : NavKey {
    @Serializable
    data object Lists : ShoppingListDestinations

    @Serializable
    data class Detail(val listId: String) : ShoppingListDestinations
}

/** The Shopping List back stack that shows [listId]'s items: the lists with that one open. */
fun shoppingListDetailStack(listId: String): List<NavKey> =
    listOf(ShoppingListDestinations.Lists, ShoppingListDestinations.Detail(listId))
