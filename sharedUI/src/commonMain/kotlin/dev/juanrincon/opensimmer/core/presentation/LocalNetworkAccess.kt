package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.local_network_allow
import opensimmer.shared.generated.resources.local_network_blocked

/**
 * Permission to reach servers on the home network. Android 17 and later block it until the person
 * allows it, and a blocked connection only looks like a server that doesn't answer.
 */
interface LocalNetworkAccess {
    /** Whether the server at [address] is on the home network and the system won't let the app reach it. */
    suspend fun isBlockedFor(address: String): Boolean

    /** Shows the system prompt and returns the answer. After repeated refusals it's no, without a prompt. */
    suspend fun request(): Boolean

    /** [request] for a button: opens the app's page in system settings if the prompt no longer shows. */
    suspend fun requestOrOpenSettings()
}

@Composable
expect fun rememberLocalNetworkAccess(): LocalNetworkAccess

/**
 * Asks for the permission if the server at [address] needs it, and shows [content] once that's
 * settled, whatever the answer; [waiting] until then. Someone already signed in when their phone moves to Android 17, or
 * who took the permission back, never passes the sign-in that asks for it.
 */
@Composable
fun LocalNetworkGate(
    address: suspend () -> String?,
    waiting: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val access = rememberLocalNetworkAccess()
    var settled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(access) {
        if (settled) return@LaunchedEffect
        val server = address()
        if (server != null && access.isBlockedFor(server)) access.request()
        settled = true
    }
    if (settled) content() else waiting()
}

/**
 * For under an address that couldn't be reached: when that's because of the missing permission, says
 * so and offers to allow it. [onAllowed] should try the address again.
 */
@Composable
fun LocalNetworkBlockedHint(address: String, onAllowed: () -> Unit) {
    if (LocalInspectionMode.current) return
    val access = rememberLocalNetworkAccess()
    val scope = rememberCoroutineScope()
    val currentOnAllowed by rememberUpdatedState(onAllowed)
    var blocked by remember(address) { mutableStateOf(false) }
    LaunchedEffect(access, address) { blocked = access.isBlockedFor(address) }
    // Back from system settings, where it may have been allowed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (blocked) {
            scope.launch {
                if (!access.isBlockedFor(address)) {
                    blocked = false
                    currentOnAllowed()
                }
            }
        }
    }
    if (!blocked) return
    Text(stringResource(Res.string.local_network_blocked))
    TextButton(
        // Allowing it resumes the screen, which tries again above.
        onClick = { scope.launch { access.requestOrOpenSettings() } },
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        Text(stringResource(Res.string.local_network_allow))
    }
}
