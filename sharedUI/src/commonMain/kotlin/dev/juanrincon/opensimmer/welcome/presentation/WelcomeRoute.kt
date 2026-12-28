package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.core.presentation.rememberLocalNetworkAccess
import dev.juanrincon.opensimmer.welcome.presentation.orbit.SsoStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeSideEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.welcome_switch_close
import opensimmer.shared.generated.resources.welcome_try_again

@Composable
fun WelcomeRoute(
    viewModel: WelcomeViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val openAuthorization = rememberAuthBrowser(
        awaiting = state.sso == SsoStatus.AwaitingBrowser,
        onDismissed = { viewModel.onEvent(WelcomeIntent.OnSsoCancelled) },
    )

    // Asked for before the first try: without it, a server at home just doesn't answer.
    val localNetwork = rememberLocalNetworkAccess()
    var continuing by remember { mutableStateOf<Job?>(null) }
    val onEvent: (WelcomeIntent) -> Unit = { event ->
        if (event != WelcomeIntent.OnContinueClicked) {
            viewModel.onEvent(event)
        } else if (continuing?.isActive != true) {
            continuing = scope.launch {
                if (localNetwork.isBlockedFor(state.serverAddress)) localNetwork.request()
                viewModel.onEvent(event)
            }
        }
    }

    // Snackbars are shown from their own coroutine: waiting for one would hold up the effects
    // behind it, including the one that opens the browser.
    viewModel.collectSideEffect { sideEffect ->
        snackbarHostState.currentSnackbarData?.dismiss()
        when (sideEffect) {
            is WelcomeSideEffect.OpenAuthorization -> openAuthorization(sideEffect.url)

            is WelcomeSideEffect.LoginFailed -> scope.launch {
                snackbarHostState.showSnackbar(message = sideEffect.message.asStringSuspend())
            }

            is WelcomeSideEffect.SsoFailed -> scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = sideEffect.message.asStringSuspend(),
                    actionLabel = getString(Res.string.welcome_try_again),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(WelcomeIntent.OnSsoClicked)
            }
        }
    }

    // Opened by Switch server over the signed-in app: closing it goes back there untouched.
    BackHandler(enabled = state.switching) { viewModel.onEvent(WelcomeIntent.OnSwitchClosed) }
    Box(modifier.fillMaxSize()) {
        WelcomeScreen(
            state = state,
            onEvent = onEvent,
            snackbarHostState = snackbarHostState,
            modifier = Modifier.fillMaxSize()
        )
        if (state.switching) {
            IconButton(
                onClick = { viewModel.onEvent(WelcomeIntent.OnSwitchClosed) },
                enabled = !state.isLoading && state.sso != SsoStatus.Exchanging,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(4.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.welcome_switch_close))
            }
        }
    }
}
