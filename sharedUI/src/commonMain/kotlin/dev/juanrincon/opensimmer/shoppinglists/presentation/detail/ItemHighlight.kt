package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailState
import kotlinx.coroutines.delay

/** The item that search opened the list for: scrolled to, and tinted until the state lets go of it. */
internal class ItemHighlight(val itemId: String?, val requester: BringIntoViewRequester)

/**
 * Brings the state's highlighted item into view. Rows sit inside their section's card, which may not
 * be on screen, so [scrollTo] goes to the card first; [itemsBeforeSections] is where the cards start.
 */
@Composable
internal fun rememberItemHighlight(
    state: ShoppingListDetailState,
    itemsBeforeSections: Int,
    scrollTo: suspend (index: Int) -> Unit,
): ItemHighlight {
    val currentState by rememberUpdatedState(state)
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(state.highlightedItemId) {
        val itemId = state.highlightedItemId ?: return@LaunchedEffect
        val section = currentState.sections.indexOfFirst { section -> section.items.any { it.id == itemId } }
        val card = when {
            section >= 0 -> itemsBeforeSections + section
            // Without sections, their controls aren't there on a phone: this lands on or right after the card.
            else -> itemsBeforeSections + currentState.sections.size
        }
        scrollTo(card)
        // A card that was collapsed takes a moment to open.
        delay(OPENING_MILLIS)
        requester.bringIntoView()
    }
    return remember(state.highlightedItemId, requester) { ItemHighlight(state.highlightedItemId, requester) }
}

@Composable
internal fun Modifier.highlighted(itemId: String, highlight: ItemHighlight): Modifier {
    val isHighlighted = itemId == highlight.itemId
    val container = MaterialTheme.colorScheme.primaryContainer
    val color by animateColorAsState(if (isHighlighted) container else container.copy(alpha = 0f))
    val tinted = background(color)
    return if (isHighlighted) tinted.bringIntoViewRequester(highlight.requester) else tinted
}

private const val OPENING_MILLIS = 350L
