package dev.juanrincon.opensimmer.navigation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthNavigationViewModel(
    private val repository: AuthRepository,
    private val serverSwitch: ServerSwitch,
) : ViewModel() {

    val isAuthenticated: StateFlow<AuthRoute> =
        repository.observeAuthState().map { authState ->
            when (authState) {
                is AuthState.Authenticated -> AuthRoute.InitialLoad
                AuthState.Loading -> AuthRoute.Splash
                AuthState.Unauthenticated -> AuthRoute.Login
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AuthRoute.Splash)

    /**
     * The server whose sign-in is open over the signed-in app, for Switch server. Closing it
     * ([cancelSwitch]) returns to the app as it was.
     */
    val switchTarget: StateFlow<ServerInfo?> get() = serverSwitch.pending

    private val replaced = Channel<Unit>(Channel.CONFLATED)

    /**
     * Emits once each time a switch finishes. The session stays signed in across a switch, so
     * [isAuthenticated] doesn't change: this is the signal to start over from InitialLoad. Held
     * here until collected, so a screen recreated meanwhile neither misses it nor sees it twice.
     */
    val sessionReplaced: Flow<Unit> = replaced.receiveAsFlow()

    init {
        viewModelScope.launch { repository.resumeSwitch() }
        serverSwitch.completed.drop(1).onEach { replaced.send(Unit) }.launchIn(viewModelScope)
    }

    fun cancelSwitch() = serverSwitch.cancel()
}
