package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.profile.domain.ProfileStats
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import kotlin.time.Instant

enum class ProfileStatus { Loading, Ready, Offline, Error }

data class ProfileAccount(
    val name: String,
    /** The username, or the email when the account has none. */
    val handle: String,
    val initials: String,
    val image: String,
    val isAdmin: Boolean,
    val householdName: String,
)

data class ServerInfo(
    val address: String,
    val host: String,
    val version: String?,
    val updateAvailable: Boolean,
    val latestVersion: String?,
    val lastSyncedAt: Instant?,
)

/** The Sign out dialog: what leaves this device, and why signing back in may be harder. */
data class SignOutUi(
    val host: String,
    /** Recipes saved for offline use, which go with the rest of the account's data. */
    val offlineCount: Int,
    val offlineBytes: Long,
    /** No connection now, so signing back in has to wait. */
    val offline: Boolean,
    /** Signed in with an API token, which keeps working on the server after sign-out. */
    val apiToken: Boolean,
    /** Waiting for the server to end the session. */
    val busy: Boolean = false,
)

data class ProfileState(
    val status: ProfileStatus = ProfileStatus.Loading,
    val account: ProfileAccount? = null,
    val stats: ProfileStats? = null,
    val permissions: UserPermissions = UserPermissions(),
    val server: ServerInfo? = null,
    val settings: DeviceSettings = DeviceSettings(),
    /** Short description of why the profile could not load, e.g. "Error 503". */
    val errorDetail: UiText? = null,
    /** The Sign out dialog, while it is open. */
    val signOut: SignOutUi? = null,
) {
    val confirmSignOut: Boolean get() = signOut != null

    /** Server-backed rows work only while the last refresh succeeded. */
    val isOnline: Boolean get() = status == ProfileStatus.Ready

    /** The "update available" hint, shown to admins until dismissed. */
    val showUpdate: Boolean
        get() = status == ProfileStatus.Ready && account?.isAdmin == true &&
            server?.updateAvailable == true &&
            settings.dismissedUpdateVersion != server.latestVersion

    /** The sections and rows to show, already filtered by what this user may see. */
    val sections: List<ProfileSectionUi> get() = visibleSections(this)
}

sealed interface ProfileIntent {
    data object OnRefresh : ProfileIntent
    data class OnRowClicked(val row: ProfileRow) : ProfileIntent
    data class OnSettingToggled(val row: ProfileRow, val value: Boolean) : ProfileIntent
    data object OnUpdateDismissed : ProfileIntent
    data object OnEditProfileClicked : ProfileIntent
    data object OnInviteClicked : ProfileIntent
    data object OnSignOutDismissed : ProfileIntent
    data object OnSignOutConfirmed : ProfileIntent
}

sealed interface ProfileSideEffect {
    /** A row that opens a screen inside the app. The UI decides whether it pushes or fills a pane. */
    data class OpenRow(val row: ProfileRow) : ProfileSideEffect

    /** A row that lives in the Mealie web app. [path] is relative to the server address. */
    data class OpenWeb(val path: String) : ProfileSideEffect
}
