package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.KeepScreenOnWhileCooking
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toTimerPresets
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

/**
 * Entry point for the full-screen cooking flow, presented as a bottom sheet by
 * [dev.juanrincon.opensimmer.core.presentation.navigation.BottomSheetSceneStrategy] rather than
 * pushed like a normal destination — see that file for why.
 */
@Composable
fun CookModeRoute(
    recipeId: String,
    onExit: () -> Unit,
    viewModel: CookModeViewModel = koinViewModel { parametersOf(recipeId) },
    modifier: Modifier = Modifier
) {
    val state by viewModel.collectAsState()
    val haptics = rememberAppHaptics()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    viewModel.collectSideEffect { effect ->
        when (effect) {
            CookModeSideEffect.Exit -> onExit()
            is CookModeSideEffect.ShowMessage -> scope.launch { snackbar.showSnackbar(effect.message.asStringSuspend()) }
            // The sound and notification come from CookTimerAlerts; this is the buzz on top.
            is CookModeSideEffect.TimerFinished -> haptics.confirm()
        }
    }

    KeepScreenOnWhileCooking()
    TimerAlertAccess(hasRunningTimer = state.timers.any { !it.isPaused })

    // Haptics are added here, once, so buttons, swipes and the desktop arrow keys all feel the same.
    val onEvent: (CookModeIntent) -> Unit = remember(viewModel, haptics) {
        { intent ->
            when (intent) {
                CookModeIntent.NextStep, CookModeIntent.PreviousStep, is CookModeIntent.JumpToStep,
                CookModeIntent.BeginSteps, CookModeIntent.AddServing, CookModeIntent.RemoveServing,
                is CookModeIntent.ToggleIngredient -> haptics.tick()
                else -> Unit
            }
            viewModel.onEvent(intent)
        }
    }

    CookModeScreen(state = state, onEvent = onEvent, onExit = onExit, modifier = modifier, snackbar = snackbar)
}

@Composable
internal fun CookModeScreen(
    state: CookModeState,
    onEvent: (CookModeIntent) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val isExpanded = isTwoPaneWidth()

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            AnimatedContent(
                targetState = state.phase,
                contentAlignment = Alignment.TopCenter
            ) { phase ->
                when (phase) {
                    // Only the steps phase has a desktop design. Mise en place and the done
                    // screen stay phone-shaped, so on a wide window they are centred at a
                    // readable width rather than stretched across it.
                    CookPhase.MISE_EN_PLACE -> MiseEnPlaceView(
                        state = state,
                        onEvent = onEvent,
                        onExit = onExit,
                        modifier = Modifier.phoneWidthOnDesktop(isExpanded)
                    )

                    CookPhase.STEPS -> if (isExpanded) {
                        CookModeDesktopConsole(state = state, onEvent = onEvent, onExit = onExit)
                    } else {
                        CookStepView(state = state, onEvent = onEvent, onExit = onExit)
                    }

                    CookPhase.DONE -> CookDoneView(
                        snackbar = snackbar,
                        state = state,
                        onEvent = onEvent,
                        onExit = onExit,
                        modifier = Modifier.phoneWidthOnDesktop(isExpanded)
                    )
                }
            }
        }
    }

    state.newTimerDraft?.let { draft ->
        val presets = remember(state.recipe) { state.steps.toTimerPresets() }
        if (isExpanded) {
            DesktopNewTimerDialog(
                draft = draft,
                presets = presets,
                stepNumber = state.stepIndex + 1,
                onDraftChange = { onEvent(CookModeIntent.UpdateTimerDraft(it)) },
                onDismiss = { onEvent(CookModeIntent.DismissNewTimerSheet) },
                onConfirm = { onEvent(CookModeIntent.ConfirmNewTimer) }
            )
        } else {
            NewTimerSheet(
                draft = draft,
                presets = presets,
                onDraftChange = { onEvent(CookModeIntent.UpdateTimerDraft(it)) },
                onDismiss = { onEvent(CookModeIntent.DismissNewTimerSheet) },
                onConfirm = { onEvent(CookModeIntent.ConfirmNewTimer) }
            )
        }
    }

    if (state.showTimerList) {
        val stepName = state.currentStep?.instruction?.summary?.asString().orEmpty()
        TimerListSheet(
            timers = state.timers,
            nowMillis = state.nowMillis,
            onDismiss = { onEvent(CookModeIntent.DismissTimerList) },
            onAddTimer = { onEvent(CookModeIntent.ShowNewTimerSheet(stepName)) },
            onPauseTimer = { onEvent(CookModeIntent.PauseTimer(it)) },
            onResumeTimer = { onEvent(CookModeIntent.ResumeTimer(it)) },
            onCancelTimer = { onEvent(CookModeIntent.CancelTimer(it)) }
        )
    }
}

/**
 * Caps a phone-shaped screen at a readable width and centres it once the window is wide enough to
 * make full-bleed silly. A no-op on compact widths.
 */
private fun Modifier.phoneWidthOnDesktop(isExpanded: Boolean): Modifier =
    if (isExpanded) this.widthIn(max = 720.dp) else this
