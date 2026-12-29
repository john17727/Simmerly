package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoveDown
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileState
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileStatus
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

fun ProfileSection.icon(): ImageVector = when (this) {
    ProfileSection.Device -> Icons.Rounded.Computer
    ProfileSection.Household -> Icons.Rounded.Home
    ProfileSection.Group -> Icons.Rounded.Groups
    ProfileSection.Server -> Icons.Rounded.Dns
    ProfileSection.About -> Icons.Rounded.Info
}

fun ProfileRow.icon(): ImageVector = when (this) {
    ProfileRow.Appearance -> Icons.Rounded.Palette
    ProfileRow.StartScreen -> Icons.Rounded.Home
    ProfileRow.Amounts -> Icons.Rounded.Straighten
    ProfileRow.KeepScreenOn -> Icons.Rounded.Restaurant
    ProfileRow.CheckedToBottom -> Icons.Rounded.Checklist
    ProfileRow.Reminders -> Icons.Rounded.Notifications
    ProfileRow.OfflineRecipes -> Icons.Rounded.DownloadForOffline
    ProfileRow.Haptics -> Icons.Rounded.Vibration
    ProfileRow.HouseholdSettings -> Icons.Rounded.Tune
    ProfileRow.Members -> Icons.Rounded.Group
    ProfileRow.Webhooks -> Icons.Rounded.Webhook
    ProfileRow.Notifiers -> Icons.Rounded.Campaign
    ProfileRow.GroupSettings -> Icons.Rounded.Settings
    ProfileRow.ManageData -> Icons.Rounded.Storage
    ProfileRow.DataMigrations -> Icons.Rounded.MoveDown
    ProfileRow.ServerStatus -> Icons.Rounded.Dns
    ProfileRow.SwitchServer -> Icons.Rounded.SwapHoriz
    ProfileRow.SignOut -> Icons.AutoMirrored.Rounded.Logout
    ProfileRow.SourceCode -> Icons.Rounded.Code
    ProfileRow.SendFeedback -> Icons.Rounded.ChatBubble
    ProfileRow.PrivacyPolicy -> Icons.Rounded.PrivacyTip
    ProfileRow.Licenses -> Icons.Rounded.Description
    ProfileRow.EditProfile -> Icons.Rounded.Edit
    ProfileRow.Invite -> Icons.Rounded.PersonAdd
}

@Composable
fun ProfileSection.title(): String = stringResource(
    when (this) {
        ProfileSection.Device -> Res.string.profile_section_device
        ProfileSection.Household -> Res.string.profile_section_household
        ProfileSection.Group -> Res.string.profile_section_group
        ProfileSection.Server -> Res.string.profile_section_server
        ProfileSection.About -> Res.string.profile_section_about
    }
)

/** The line under a section's title; offline server-backed sections say they're unavailable. */
@Composable
fun ProfileSection.subtitle(state: ProfileState, appVersion: String): String = when {
    needsServer(this) && !state.isOnline && state.status == ProfileStatus.Offline ->
        stringResource(Res.string.profile_available_online_sentence)
    this == ProfileSection.Device -> stringResource(Res.string.profile_section_device_sub)
    this == ProfileSection.Household -> state.account?.householdName?.takeIf { it.isNotBlank() }
        ?.let { stringResource(Res.string.profile_section_household_sub, it) }
        ?: stringResource(Res.string.profile_section_household_sub_unnamed)
    this == ProfileSection.Group -> stringResource(Res.string.profile_section_group_sub)
    this == ProfileSection.Server -> stringResource(Res.string.profile_section_server_sub)
    else -> stringResource(Res.string.profile_section_about_sub, appVersion)
}

/** The short line under a section in the two-pane list. */
@Composable
fun ProfileSection.summary(state: ProfileState): String = when {
    needsServer(this) && state.status == ProfileStatus.Offline ->
        stringResource(Res.string.profile_available_online)
    this == ProfileSection.Device -> stringResource(Res.string.profile_summary_device)
    this == ProfileSection.Household -> stringResource(Res.string.profile_summary_household)
    this == ProfileSection.Group -> stringResource(Res.string.profile_summary_group)
    this == ProfileSection.Server -> serverStatusLine(state).substringBefore(" · ").let { head ->
        state.server?.host?.takeIf { it.isNotBlank() }?.let { "$it · $head" } ?: head
    }
    else -> stringResource(Res.string.profile_summary_about)
}

private fun needsServer(section: ProfileSection) =
    section == ProfileSection.Household || section == ProfileSection.Group

@Composable
fun ProfileRow.title(state: ProfileState): String = when (this) {
    ProfileRow.ServerStatus -> state.server?.host?.takeIf { it.isNotBlank() }
        ?: stringResource(Res.string.profile_server_unknown)
    else -> stringResource(
        when (this) {
            ProfileRow.Appearance -> Res.string.profile_row_appearance
            ProfileRow.StartScreen -> Res.string.profile_row_start_screen
            ProfileRow.Amounts -> Res.string.profile_row_amounts
            ProfileRow.KeepScreenOn -> Res.string.profile_row_keep_screen_on
            ProfileRow.CheckedToBottom -> Res.string.profile_row_checked_to_bottom
            ProfileRow.Reminders -> Res.string.profile_row_reminders
            ProfileRow.OfflineRecipes -> Res.string.profile_row_offline_recipes
            ProfileRow.Haptics -> Res.string.profile_row_haptics
            ProfileRow.HouseholdSettings -> Res.string.profile_row_household_settings
            ProfileRow.Members -> Res.string.profile_row_members
            ProfileRow.Webhooks -> Res.string.profile_row_webhooks
            ProfileRow.Notifiers -> Res.string.profile_row_notifiers
            ProfileRow.GroupSettings -> Res.string.profile_row_group_settings
            ProfileRow.ManageData -> Res.string.profile_row_manage_data
            ProfileRow.DataMigrations -> Res.string.profile_row_data_migrations
            ProfileRow.SwitchServer -> Res.string.profile_row_switch_server
            ProfileRow.SignOut -> Res.string.profile_row_sign_out
            ProfileRow.SourceCode -> Res.string.profile_row_source_code
            ProfileRow.SendFeedback -> Res.string.profile_row_send_feedback
            ProfileRow.PrivacyPolicy -> Res.string.profile_row_privacy_policy
            ProfileRow.Licenses -> Res.string.profile_row_licenses
            ProfileRow.EditProfile -> Res.string.profile_edit_profile
            ProfileRow.Invite -> Res.string.profile_invite_someone
            ProfileRow.ServerStatus -> Res.string.profile_server_unknown
        }
    )
}

/** The grey line under a row's title, or null when the row has none. */
@Composable
fun ProfileRow.subtitle(state: ProfileState): String? = when (this) {
    ProfileRow.Appearance -> appearanceSummary(state.settings)
    ProfileRow.Amounts -> stringResource(Res.string.profile_row_amounts_sub)
    ProfileRow.KeepScreenOn -> stringResource(Res.string.profile_row_keep_screen_on_sub)
    ProfileRow.CheckedToBottom -> stringResource(Res.string.profile_row_checked_to_bottom_sub)
    ProfileRow.Reminders -> stringResource(Res.string.profile_row_reminders_sub)
    ProfileRow.OfflineRecipes -> stringResource(Res.string.profile_row_offline_recipes_sub)
    ProfileRow.HouseholdSettings -> stringResource(Res.string.profile_row_household_settings_sub)
    ProfileRow.Members -> stringResource(Res.string.profile_row_members_sub)
    ProfileRow.Webhooks -> stringResource(Res.string.profile_row_webhooks_sub)
    ProfileRow.Notifiers -> stringResource(Res.string.profile_row_notifiers_sub)
    ProfileRow.GroupSettings -> stringResource(Res.string.profile_row_group_settings_sub)
    ProfileRow.ManageData -> stringResource(Res.string.profile_row_manage_data_sub)
    ProfileRow.DataMigrations -> stringResource(Res.string.profile_row_data_migrations_sub)
    ProfileRow.ServerStatus -> serverStatusLine(state)
    ProfileRow.SourceCode -> stringResource(Res.string.profile_row_source_code_sub)
    else -> null
}

/** The value shown at the trailing edge of a row, e.g. the current start screen. */
@Composable
fun ProfileRow.value(state: ProfileState): String? = when (this) {
    ProfileRow.StartScreen -> stringResource(state.settings.startScreen.label())
    ProfileRow.Amounts -> stringResource(state.settings.amountFormat.numbers.label())
    else -> null
}

@Composable
private fun appearanceSummary(settings: DeviceSettings): String {
    val theme = stringResource(
        when (settings.themeMode) {
            ThemeMode.System -> Res.string.profile_theme_system
            ThemeMode.Light -> Res.string.profile_theme_light
            ThemeMode.Dark -> Res.string.profile_theme_dark
        }
    )
    val color = if (settings.dynamicColor) {
        stringResource(Res.string.profile_dynamic_color)
    } else {
        settings.accent.label()
    }
    return stringResource(Res.string.profile_appearance_summary, theme, color)
}

/** "Connected · Mealie v3.31 · Up to date", "Connecting…", "Offline · last synced 9:41 AM"… */
@Composable
fun serverStatusLine(state: ProfileState): String {
    val version = state.server?.version.orEmpty().trimStart('v')
    return when (state.status) {
        ProfileStatus.Loading -> stringResource(Res.string.profile_server_connecting)
        ProfileStatus.Offline -> stringResource(
            Res.string.profile_server_offline,
            state.server?.lastSyncedAt?.let { formatSyncTime(it) } ?: "—",
        )
        ProfileStatus.Error -> stringResource(
            Res.string.profile_server_not_responding,
            state.errorDetail?.asString().orEmpty(),
        )
        ProfileStatus.Ready -> when {
            version.isEmpty() -> stringResource(Res.string.profile_server_unknown)
            state.showUpdate || state.server?.latestVersion == null ->
                stringResource(Res.string.profile_server_connected, version)
            else -> stringResource(Res.string.profile_server_connected_latest, version)
        }
    }
}
