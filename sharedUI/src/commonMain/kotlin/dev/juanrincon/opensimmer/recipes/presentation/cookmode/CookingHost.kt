package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.cook_keep_cooking
import opensimmer.shared.generated.resources.cook_stop_and_start
import opensimmer.shared.generated.resources.cook_stop_cooking_step_text
import opensimmer.shared.generated.resources.cook_stop_cooking_text
import opensimmer.shared.generated.resources.cook_stop_cooking_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.orbitmvi.orbit.compose.collectAsState as collectOrbitState
import org.orbitmvi.orbit.compose.collectSideEffect

/** The recipe being cooked, which has no use for a Start cooking button. */
val LocalCookingRecipeId = compositionLocalOf<String?> { null }

/** Lets a phone screen with its own footer have the bar above that footer; see [CookingBarAboveFooter]. */
@Stable
private class CookingBarSlot {
    /** The screens drawing the bar themselves. */
    var claims by mutableIntStateOf(0)
}

private class CookingBarContent(val slot: CookingBarSlot, val cook: ActiveCook?, val onOpen: () -> Unit)

private val LocalCookingBar = compositionLocalOf<CookingBarContent?> { null }

/**
 * Everything about cooking that isn't part of one screen: the bar under [content] while something is
 * being cooked, cook mode itself over everything, and asking before another recipe takes over.
 *
 * [content] gets what a Start cooking button should call.
 */
@Composable
fun CookingHost(
    modifier: Modifier = Modifier,
    session: CookSession = koinInject(),
    /** Cook mode came up over everything, or left again. */
    onCookModeChanged: (Boolean) -> Unit = {},
    content: @Composable (startCooking: (recipeId: String) -> Unit) -> Unit,
) {
    val cook by session.current.collectAsState()
    var isOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isOpen && cook != null) { onCookModeChanged(isOpen && cook != null) }
    // Asked for while another recipe is being cooked.
    var nextRecipeId by remember { mutableStateOf<String?>(null) }
    val start: (String) -> Unit = { recipeId ->
        session.start(recipeId)
        isOpen = true
    }

    // The keyboard leaves too little room for the bar, and whoever is typing is busy with something else.
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val active = cook?.takeIf { !keyboardOpen }

    val slot = remember { CookingBarSlot() }
    val bar = remember(slot, active) { CookingBarContent(slot, active, onOpen = { isOpen = true }) }
    val isBarHere = active != null && slot.claims == 0
    val bottomInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)

    Column(modifier) {
        Box(Modifier.weight(1f).then(if (isBarHere) Modifier.consumeWindowInsets(bottomInsets) else Modifier)) {
            CompositionLocalProvider(LocalCookingBar provides bar, LocalCookingRecipeId provides cook?.recipeId) {
                content { recipeId ->
                    if (cook == null || cook?.recipeId == recipeId) start(recipeId) else nextRecipeId = recipeId
                }
            }
        }
        if (isBarHere) {
            // Its color carries on under the gesture area, on screens without the navigation bar.
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.windowInsetsPadding(bottomInsets)) { CookingBarRoute(bar) }
            }
        }
    }

    cook?.let { current ->
        if (isOpen) {
            CookModeSheet(
                viewModel = current.viewModel,
                onKeepCooking = { isOpen = false },
                onEnd = {
                    isOpen = false
                    session.end()
                },
                onSaved = {
                    isOpen = false
                    session.finish()
                },
            )
        } else {
            // Taken here too, or every timer that rang meanwhile would buzz on opening cook mode.
            val haptics = rememberAppHaptics()
            current.viewModel.collectSideEffect { effect ->
                when (effect) {
                    CookModeSideEffect.Exit -> session.finish()
                    is CookModeSideEffect.TimerFinished -> haptics.confirm()
                    is CookModeSideEffect.ShowMessage -> Unit
                }
            }
        }
        nextRecipeId?.let { next ->
            StopCookingDialog(
                state = current.viewModel.collectOrbitState().value,
                onStop = {
                    nextRecipeId = null
                    start(next)
                },
                onDismiss = { nextRecipeId = null },
            )
        }
    }
}

/**
 * For a phone screen's footer: puts the cooking bar right above it, rather than under it where
 * [CookingHost] would. Shows nothing when there is nothing cooking.
 */
@Composable
fun CookingBarAboveFooter() {
    val bar = LocalCookingBar.current
    // Wider windows have the bar under all of their panes.
    if (bar == null || isMediumWidthOrWider()) return
    DisposableEffect(bar.slot) {
        bar.slot.claims++
        onDispose { bar.slot.claims-- }
    }
    CookingBarRoute(bar)
}

/** Reads the state here, so that a running timer redraws the bar and nothing else. */
@Composable
private fun CookingBarRoute(bar: CookingBarContent) {
    val viewModel = bar.cook?.viewModel ?: return
    val state by viewModel.collectOrbitState()
    if (isMediumWidthOrWider()) {
        WideCookingBar(state, viewModel::onEvent, bar.onOpen)
    } else {
        CookingBar(state, viewModel::onEvent, bar.onOpen)
    }
}

@Composable
internal fun StopCookingDialog(state: CookModeState, onStop: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.cook_stop_cooking_title, state.recipe.title.asString())) },
        text = {
            Text(
                if (state.phase == CookPhase.STEPS) {
                    stringResource(Res.string.cook_stop_cooking_step_text, state.stepIndex + 1, state.recipe.instructions.size)
                } else {
                    stringResource(Res.string.cook_stop_cooking_text)
                }
            )
        },
        confirmButton = { TextButton(onClick = onStop) { Text(stringResource(Res.string.cook_stop_and_start)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cook_keep_cooking)) } },
    )
}
