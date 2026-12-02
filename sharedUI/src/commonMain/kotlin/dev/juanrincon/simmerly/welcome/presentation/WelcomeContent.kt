package dev.juanrincon.simmerly.welcome.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dev.juanrincon.simmerly.core.presentation.asStringSuspend
import dev.juanrincon.simmerly.welcome.presentation.orbit.SsoStatus
import dev.juanrincon.simmerly.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.simmerly.welcome.presentation.orbit.WelcomeSideEffect
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.welcome_try_again

@Composable
fun WelcomeContent(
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

    WelcomeScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier.fillMaxSize()
    )
}
