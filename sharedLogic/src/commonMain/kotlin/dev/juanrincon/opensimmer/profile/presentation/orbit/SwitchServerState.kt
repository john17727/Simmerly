package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.offline.domain.OfflineFootprint

/** What the typed address turned out to be. */
sealed interface SwitchPhase {
    /** Nothing typed yet. */
    data object Start : SwitchPhase
    data object Checking : SwitchPhase
    data class Found(val server: ServerInfo) : SwitchPhase

    /** The server this app is already signed in to. */
    data object Same : SwitchPhase
    data object Unreachable : SwitchPhase
}

data class SwitchServerState(
    /** The server signed in to now, as a host name. */
    val currentHost: String = "",
    val accountName: String = "",
    val householdName: String = "",
    val address: String = "",
    val phase: SwitchPhase = SwitchPhase.Start,
    /** The "Switch to …?" step, which says what leaves this device. */
    val confirming: Boolean = false,
    val footprint: OfflineFootprint? = null,
) {
    val found: ServerInfo? get() = (phase as? SwitchPhase.Found)?.server

    val canContinue: Boolean get() = found != null

    /** The found server's host, for the confirm step's title. */
    val targetHost: String get() = found?.address?.substringAfter("://").orEmpty()
}

sealed interface SwitchServerIntent {
    data class OnAddressChanged(val value: String) : SwitchServerIntent

    /** The keyboard's Go: check now rather than after the pause, or again if there was no answer. */
    data object OnCheckNow : SwitchServerIntent
    data object OnContinue : SwitchServerIntent

    /** Back from the confirm step to the address. */
    data object OnConfirmBack : SwitchServerIntent

    /** Opens sign-in for the new server; the current session stays until it succeeds. */
    data object OnGoToSignIn : SwitchServerIntent
}

sealed interface SwitchServerSideEffect {
    /** Sign-in for the new server is opening over the app; this screen should close. */
    data object Close : SwitchServerSideEffect
}
