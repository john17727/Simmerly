package dev.juanrincon.simmerly.navigation.app

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Moves around the app by changing [state], after the official multiple-back-stacks recipe.
 * Navigation within a tab stays with that tab's destinations, which push and pop their own stack.
 */
class Navigator(private val state: NavigationState) {

    private val reselected = MutableSharedFlow<TopLevelRoute>(extraBufferCapacity = 1)

    /** A tab tapped while already showing, e.g. to scroll it back to the top. */
    val reselectEvents: SharedFlow<TopLevelRoute> = reselected.asSharedFlow()

    /** Shows [route], as it was left. */
    fun selectTab(route: TopLevelRoute) {
        if (route == state.topLevelRoute) reselected.tryEmit(route)
        state.topLevelRoute = route
    }

    /**
     * Shows [stack] in the tab it belongs to, replacing what that tab had: how one tab opens
     * something in another (a recipe's "View list"), and how the start screen and links open a
     * screen with the screens a user would have come through beneath it (a synthetic back stack).
     */
    fun navigateTo(stack: List<NavKey>) {
        require(stack.isNotEmpty()) { "A back stack needs at least one key" }
        val route = stack.first().topLevelRoute()
        require(stack.all { it.topLevelRoute() == route }) { "$stack spans more than one tab" }
        val target = state.stack(route)
        if (target.toList() != stack) {
            target.clear()
            target.addAll(stack)
        }
        state.topLevelRoute = route
    }

    /**
     * Back: pops the current tab's stack, or, at the root of a tab other than the start tab,
     * returns to the start tab. At the start tab's root NavDisplay has nothing to go back to, so
     * the system closes the app.
     */
    fun goBack() {
        val stack = state.currentStack
        when {
            stack.size > 1 -> stack.removeLastOrNull()
            state.topLevelRoute != state.startRoute -> state.topLevelRoute = state.startRoute
        }
    }
}
