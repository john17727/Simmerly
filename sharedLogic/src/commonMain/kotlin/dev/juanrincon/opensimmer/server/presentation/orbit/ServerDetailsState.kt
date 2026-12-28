package dev.juanrincon.opensimmer.server.presentation.orbit

import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import dev.juanrincon.opensimmer.server.domain.ServerDetails
import kotlin.time.Instant

/** How the server answered when this screen asked. */
sealed interface ServerConnection {
    /** No answer yet. */
    data object Checking : ServerConnection
    data object Connected : ServerConnection

    /** This device has no connection; the details are what OpenSimmer knew last. */
    data object Offline : ServerConnection

    /** The device is online but Mealie didn't answer. */
    data class Unreachable(val reason: UnreachableReason) : ServerConnection
}

enum class UnreachableReason { ServerError, TimedOut, NotFound, Other }

/** Send a test email: the address and how the last try went. */
data class EmailTest(
    val to: String,
    val sending: Boolean = false,
    val failure: EmailTestFailure? = null,
)

data class ServerDetailsState(
    /** As signed in with, e.g. `https://mealie.home.lan`. */
    val address: String = "",
    val host: String = "",
    val connection: ServerConnection = ServerConnection.Checking,
    /** A retry is under way; the last answer is still shown meanwhile. */
    val retrying: Boolean = false,
    val details: ServerDetails? = null,
    /** When [details] were fetched. */
    val detailsSyncedAt: Instant? = null,
    /** When the app last synced the account, for "Last synced". */
    val lastSyncedAt: Instant? = null,
    val accountName: String = "",
    val accountEmail: String = "",
    val isAdmin: Boolean = false,
    val loginMethod: LoginMethod? = null,
    val dismissedUpdateVersion: String? = null,
    val emailTest: EmailTest? = null,
) {
    val isOffline: Boolean get() = connection == ServerConnection.Offline
    val isUnreachable: Boolean get() = connection is ServerConnection.Unreachable

    /** Health, details and maintenance: for admins, while the server is answering or cached. */
    val showAdmin: Boolean get() = isAdmin && !isUnreachable && details?.admin != null

    /** Storage and Backups need the server. */
    val maintenanceEnabled: Boolean get() = connection == ServerConnection.Connected

    val canSendTestEmail: Boolean
        get() = connection == ServerConnection.Connected && details?.admin?.emailReady == true

    /** The update banner, unless this version was dismissed with "Not now". */
    val showUpdateBanner: Boolean
        get() {
            val latest = details?.admin?.takeIf { it.updateAvailable }?.latestVersion ?: return false
            return showAdmin && latest.trimStart('v') != dismissedUpdateVersion?.trimStart('v')
        }
}

sealed interface ServerDetailsIntent {
    data object RetryClicked : ServerDetailsIntent
    data object UpdateDismissed : ServerDetailsIntent
    data object SendTestClicked : ServerDetailsIntent
    data class EmailChanged(val to: String) : ServerDetailsIntent
    data object EmailSendClicked : ServerDetailsIntent
    data object EmailDismissed : ServerDetailsIntent
}

sealed interface ServerDetailsSideEffect {
    data class EmailSent(val to: String) : ServerDetailsSideEffect
}
