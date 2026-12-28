package dev.juanrincon.opensimmer.server.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.plainTextClipEntry
import dev.juanrincon.opensimmer.core.presentation.rememberIs24HourClock
import dev.juanrincon.opensimmer.profile.presentation.components.LinkRow
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.formatSyncMoment
import dev.juanrincon.opensimmer.profile.presentation.formatSyncTime
import dev.juanrincon.opensimmer.server.domain.AdminDetails
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import dev.juanrincon.opensimmer.server.domain.ServerDetails
import dev.juanrincon.opensimmer.server.presentation.orbit.EmailTest
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerConnection
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsState
import dev.juanrincon.opensimmer.server.presentation.orbit.UnreachableReason
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.welcome.presentation.sageTextColor
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_date_time
import opensimmer.shared.generated.resources.profile_cancel
import opensimmer.shared.generated.resources.profile_row_switch_server
import opensimmer.shared.generated.resources.server_address
import opensimmer.shared.generated.resources.server_address_copied
import opensimmer.shared.generated.resources.server_backups
import opensimmer.shared.generated.resources.server_backups_count
import opensimmer.shared.generated.resources.server_backups_newest
import opensimmer.shared.generated.resources.server_backups_none
import opensimmer.shared.generated.resources.server_base_url
import opensimmer.shared.generated.resources.server_base_url_note
import opensimmer.shared.generated.resources.server_build
import opensimmer.shared.generated.resources.server_build_value
import opensimmer.shared.generated.resources.server_chip_checking
import opensimmer.shared.generated.resources.server_chip_connected
import opensimmer.shared.generated.resources.server_chip_connected_plain
import opensimmer.shared.generated.resources.server_chip_offline
import opensimmer.shared.generated.resources.server_chip_offline_plain
import opensimmer.shared.generated.resources.server_chip_retrying
import opensimmer.shared.generated.resources.server_chip_unreachable
import opensimmer.shared.generated.resources.server_chip_unreachable_plain
import opensimmer.shared.generated.resources.server_copy
import opensimmer.shared.generated.resources.server_database
import opensimmer.shared.generated.resources.server_email
import opensimmer.shared.generated.resources.server_email_body
import opensimmer.shared.generated.resources.server_email_failed
import opensimmer.shared.generated.resources.server_email_failed_hint
import opensimmer.shared.generated.resources.server_email_network
import opensimmer.shared.generated.resources.server_email_not_set
import opensimmer.shared.generated.resources.server_email_not_set_note
import opensimmer.shared.generated.resources.server_email_send
import opensimmer.shared.generated.resources.server_email_sending
import opensimmer.shared.generated.resources.server_email_sent
import opensimmer.shared.generated.resources.server_email_title
import opensimmer.shared.generated.resources.server_email_to
import opensimmer.shared.generated.resources.server_footer
import opensimmer.shared.generated.resources.server_groups_count
import opensimmer.shared.generated.resources.server_health_foot
import opensimmer.shared.generated.resources.server_health_version
import opensimmer.shared.generated.resources.server_hours
import opensimmer.shared.generated.resources.server_households_count
import opensimmer.shared.generated.resources.server_just_now
import opensimmer.shared.generated.resources.server_last_synced
import opensimmer.shared.generated.resources.server_member_note
import opensimmer.shared.generated.resources.server_method_password
import opensimmer.shared.generated.resources.server_method_sso
import opensimmer.shared.generated.resources.server_method_sso_plain
import opensimmer.shared.generated.resources.server_method_token
import opensimmer.shared.generated.resources.server_never
import opensimmer.shared.generated.resources.server_new_accounts
import opensimmer.shared.generated.resources.server_new_people_join
import opensimmer.shared.generated.resources.server_new_people_note
import opensimmer.shared.generated.resources.server_not_set
import opensimmer.shared.generated.resources.server_note_admin
import opensimmer.shared.generated.resources.server_offline_body
import opensimmer.shared.generated.resources.server_offline_body_plain
import opensimmer.shared.generated.resources.server_offline_title
import opensimmer.shared.generated.resources.server_people
import opensimmer.shared.generated.resources.server_people_count
import opensimmer.shared.generated.resources.server_ready
import opensimmer.shared.generated.resources.server_reason_not_found
import opensimmer.shared.generated.resources.server_reason_server_error
import opensimmer.shared.generated.resources.server_reason_timed_out
import opensimmer.shared.generated.resources.server_role_admin
import opensimmer.shared.generated.resources.server_section_about
import opensimmer.shared.generated.resources.server_section_connection
import opensimmer.shared.generated.resources.server_section_details
import opensimmer.shared.generated.resources.server_section_health
import opensimmer.shared.generated.resources.server_section_maintenance
import opensimmer.shared.generated.resources.server_send_test
import opensimmer.shared.generated.resources.server_set
import opensimmer.shared.generated.resources.server_sign_in_ways
import opensimmer.shared.generated.resources.server_signed_in_as
import opensimmer.shared.generated.resources.server_signup_invite
import opensimmer.shared.generated.resources.server_signup_invite_note
import opensimmer.shared.generated.resources.server_signup_open
import opensimmer.shared.generated.resources.server_signup_open_note
import opensimmer.shared.generated.resources.server_sso
import opensimmer.shared.generated.resources.server_sso_not_ready
import opensimmer.shared.generated.resources.server_sso_not_ready_note
import opensimmer.shared.generated.resources.server_sso_ready
import opensimmer.shared.generated.resources.server_stay_note
import opensimmer.shared.generated.resources.server_stay_note_token
import opensimmer.shared.generated.resources.server_stay_signed_in
import opensimmer.shared.generated.resources.server_storage
import opensimmer.shared.generated.resources.server_storage_used
import opensimmer.shared.generated.resources.server_title
import opensimmer.shared.generated.resources.server_try_again
import opensimmer.shared.generated.resources.server_trying
import opensimmer.shared.generated.resources.server_unreachable_body
import opensimmer.shared.generated.resources.server_unused_images
import opensimmer.shared.generated.resources.server_up_to_date
import opensimmer.shared.generated.resources.server_update_available
import opensimmer.shared.generated.resources.server_update_body
import opensimmer.shared.generated.resources.server_update_not_now
import opensimmer.shared.generated.resources.server_update_note
import opensimmer.shared.generated.resources.server_update_title
import opensimmer.shared.generated.resources.server_update_whats_new
import opensimmer.shared.generated.resources.server_version
import opensimmer.shared.generated.resources.server_version_available
import opensimmer.shared.generated.resources.server_version_value
import opensimmer.shared.generated.resources.server_ways_password
import opensimmer.shared.generated.resources.server_ways_password_and
import opensimmer.shared.generated.resources.server_ways_tokens
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Server details' pages: Storage and cleanup, and Backups. */
internal const val SERVER_STORAGE_PAGE = "storage"
internal const val SERVER_BACKUPS_PAGE = "backups"

/** Server details on a phone, full screen. Storage and Backups open as [onOpenPage]. */
@Composable
fun ServerDetailsRoute(
    onBack: () -> Unit,
    onSwitchServer: () -> Unit,
    onOpenPage: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerDetailsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    CollectEmailSent(viewModel, snackbar)
    ServerDetailsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onSwitchServer = onSwitchServer,
        onOpenPage = onOpenPage,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with the test email sheet. */
@Composable
internal fun ServerDetailsScreen(
    state: ServerDetailsState,
    onEvent: (ServerDetailsIntent) -> Unit,
    onBack: () -> Unit,
    onSwitchServer: () -> Unit,
    onOpenPage: (String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.server_title),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        ServerDetailsBody(
            state = state,
            onEvent = onEvent,
            onSwitchServer = onSwitchServer,
            onOpenPage = onOpenPage,
            snackbar = snackbar,
            columns = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    state.emailTest?.let { EmailTestSheet(it, onEvent) }
}

/**
 * Server details in the two-pane detail pane, with Storage and Backups opening inside it under
 * their own header.
 */
@Composable
fun ServerPane(
    breadcrumb: String,
    onBack: () -> Unit,
    onSwitchServer: () -> Unit,
    snackbar: SnackbarHostState,
) {
    // Storage can lead on to Backups, so the pages stack: "storage/backups".
    var pages by rememberSaveable { mutableStateOf("") }
    val stack = pages.split('/').filter { it.isNotEmpty() }
    val open: (String) -> Unit = { pages = (stack + it).joinToString("/") }
    when (val page = stack.lastOrNull()) {
        SERVER_STORAGE_PAGE, SERVER_BACKUPS_PAGE -> {
            val close = { pages = stack.dropLast(1).joinToString("/") }
            BackHandler(onBack = close)
            SubScreenHeader(
                breadcrumb = stringResource(
                    if (stack.size > 1) Res.string.server_storage else Res.string.server_title
                ),
                title = stringResource(if (page == SERVER_STORAGE_PAGE) Res.string.server_storage else Res.string.server_backups),
                onBack = close,
            )
            if (page == SERVER_STORAGE_PAGE) {
                ServerStoragePaneRoute(snackbar = snackbar, onOpenBackups = { open(SERVER_BACKUPS_PAGE) })
            } else {
                ServerBackupsPaneRoute(snackbar = snackbar)
            }
        }
        else -> {
            SubScreenHeader(breadcrumb = breadcrumb, title = stringResource(Res.string.server_title), onBack = onBack)
            ServerDetailsPaneRoute(snackbar = snackbar, onSwitchServer = onSwitchServer, onOpenPage = open)
        }
    }
}

/** The body without a header, for the two-pane layout. */
@Composable
fun ServerDetailsPaneRoute(
    snackbar: SnackbarHostState,
    onSwitchServer: () -> Unit,
    onOpenPage: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerDetailsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    CollectEmailSent(viewModel, snackbar)
    ServerDetailsBody(
        state = state,
        onEvent = viewModel::onEvent,
        onSwitchServer = onSwitchServer,
        onOpenPage = onOpenPage,
        snackbar = snackbar,
        columns = true,
        modifier = modifier.fillMaxWidth(),
    )
    state.emailTest?.let { EmailTestDialog(it, viewModel::onEvent) }
}

@Composable
private fun CollectEmailSent(viewModel: ServerDetailsViewModel, snackbar: SnackbarHostState) {
    LaunchedEffect(viewModel) {
        // Each snackbar runs in its own child of this effect, so a waiting one doesn't hold up the
        // next side effect.
        val effectScope = this
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                is ServerDetailsSideEffect.EmailSent -> effectScope.launch {
                    snackbar.showSnackbar(getString(Res.string.server_email_sent, effect.to))
                }
            }
        }
    }
}

/**
 * The sections, one under another; with [columns] and room for two, side by side in rows, as the
 * foldable and desktop boards lay them out.
 */
@Composable
internal fun ServerDetailsBody(
    state: ServerDetailsState,
    onEvent: (ServerDetailsIntent) -> Unit,
    onSwitchServer: () -> Unit,
    onOpenPage: (String) -> Unit,
    snackbar: SnackbarHostState,
    columns: Boolean,
    modifier: Modifier = Modifier,
) {
    val details = state.details
    val sections = buildList<@Composable () -> Unit> {
        add { ConnectionSection(state, snackbar) }
        if (details != null) add { AboutSection(state, details) }
        val admin = details?.admin
        if (state.showAdmin && admin != null) {
            add { HealthSection(state, details, admin, onEvent) }
            add { DetailsSection(admin) }
            add { MaintenanceSection(state, admin, onOpenPage) }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (state.isOffline) {
            SettingsNotice(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(Res.string.server_offline_title),
                body = state.detailsSyncedAt?.let { stringResource(Res.string.server_offline_body, formatSyncTime(it)) }
                    ?: stringResource(Res.string.server_offline_body_plain),
            )
        }
        ServerHero(state, onEvent, onSwitchServer)
        val latest = details?.admin?.latestVersion
        if (state.showUpdateBanner && latest != null) {
            UpdateBanner(latest, details.version, onEvent)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (columns && maxWidth >= TWO_COLUMNS_MIN) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                sections.chunked(perRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                        row.forEach { section -> Box(Modifier.weight(1f)) { section() } }
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (!state.isAdmin && details != null) {
            SettingsNotice(icon = Icons.Rounded.AdminPanelSettings, body = stringResource(Res.string.server_member_note))
        }
        Text(
            stringResource(Res.string.server_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Two 320dp columns and the gap between them. */
private val TWO_COLUMNS_MIN: Dp = 664.dp

// region Hero

@Composable
private fun ServerHero(state: ServerDetailsState, onEvent: (ServerDetailsIntent) -> Unit, onSwitchServer: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val sage = sageTextColor()
    val connection = state.connection
    val [background, accent] = when (connection) {
        is ServerConnection.Unreachable -> Brush.linearGradient(listOf(scheme.errorContainer, scheme.errorContainer)) to scheme.error
        ServerConnection.Offline, ServerConnection.Checking ->
            Brush.linearGradient(listOf(scheme.surfaceContainerHigh, scheme.surfaceContainerHigh)) to scheme.onSurfaceVariant
        ServerConnection.Connected -> Brush.linearGradient(
            listOf(scheme.tertiaryContainer.copy(alpha = 0.55f), scheme.tertiaryContainer.copy(alpha = 0.2f), scheme.surface),
        ) to sage
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = scheme.surfaceContainerLowest,
                shadowElevation = 2.dp,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    state.host,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusChip(state, accent)
            }
        }
        if (connection is ServerConnection.Unreachable) {
            Text(
                stringResource(Res.string.server_unreachable_body, state.address),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onEvent(ServerDetailsIntent.RetryClicked) },
                    enabled = !state.retrying,
                    shape = CircleShape,
                    modifier = Modifier.height(40.dp),
                ) {
                    if (state.retrying) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (state.retrying) Res.string.server_trying else Res.string.server_try_again))
                }
                OutlinedButton(onClick = onSwitchServer, shape = CircleShape, modifier = Modifier.height(40.dp)) {
                    Text(stringResource(Res.string.profile_row_switch_server))
                }
            }
        }
    }
}

@Composable
private fun StatusChip(state: ServerDetailsState, color: Color) {
    val version = state.details?.version
    val [icon, text] = when (val connection = state.connection) {
        ServerConnection.Checking -> Icons.Rounded.Sync to stringResource(Res.string.server_chip_checking)
        ServerConnection.Connected -> Icons.Rounded.CloudDone to (
            version?.let { stringResource(Res.string.server_chip_connected, it) }
                ?: stringResource(Res.string.server_chip_connected_plain)
            )
        ServerConnection.Offline -> Icons.Rounded.CloudOff to (
            state.lastSyncedAt?.let { stringResource(Res.string.server_chip_offline, formatSyncTime(it)) }
                ?: stringResource(Res.string.server_chip_offline_plain)
            )
        is ServerConnection.Unreachable -> Icons.Rounded.Error to when {
            state.retrying -> stringResource(Res.string.server_chip_retrying)
            else -> connection.reason.label()?.let { stringResource(Res.string.server_chip_unreachable, it) }
                ?: stringResource(Res.string.server_chip_unreachable_plain)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .height(24.dp)
            .padding(start = 6.dp, end = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun UnreachableReason.label(): String? = when (this) {
    UnreachableReason.ServerError -> stringResource(Res.string.server_reason_server_error)
    UnreachableReason.TimedOut -> stringResource(Res.string.server_reason_timed_out)
    UnreachableReason.NotFound -> stringResource(Res.string.server_reason_not_found)
    UnreachableReason.Other -> null
}

@Composable
private fun UpdateBanner(latest: String, current: String, onEvent: (ServerDetailsIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.primaryContainer.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = scheme.error)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(Res.string.server_update_title, latest),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(Res.string.server_update_body, current),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = { onEvent(ServerDetailsIntent.UpdateDismissed) }) {
                    Text(stringResource(Res.string.server_update_not_now), color = scheme.error)
                }
                FilledTonalButton(
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://github.com/mealie-recipes/mealie/releases/tag/v${latest.trimStart('v')}")
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ),
                ) {
                    Text(stringResource(Res.string.server_update_whats_new))
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// endregion

// region Sections

@Composable
private fun ConnectionSection(state: ServerDetailsState, snackbar: SnackbarHostState) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val addressLabel = stringResource(Res.string.server_address)
    SettingsSection(heading = stringResource(Res.string.server_section_connection)) {
        SettingsCard {
            DetailRow(
                icon = Icons.Rounded.Link,
                label = addressLabel,
                value = state.address,
                trailing = {
                    IconButton(onClick = {
                        scope.launch {
                            clipboard.setClipEntry(plainTextClipEntry(state.address))
                            snackbar.showSnackbar(getString(Res.string.server_address_copied))
                        }
                    }) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(Res.string.server_copy, addressLabel),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
            Divider()
            DetailRow(
                icon = Icons.Rounded.AccountCircle,
                label = stringResource(Res.string.server_signed_in_as),
                value = state.accountName,
                note = signedInNote(state),
            )
            Divider()
            DetailRow(
                icon = Icons.Rounded.Sync,
                label = stringResource(Res.string.server_last_synced),
                value = lastSyncedText(state),
            )
        }
    }
}

@Composable
private fun signedInNote(state: ServerDetailsState): String? {
    val method = when (state.loginMethod) {
        LoginMethod.Password -> stringResource(Res.string.server_method_password)
        LoginMethod.Sso -> state.details?.ssoName?.let { stringResource(Res.string.server_method_sso, it) }
            ?: stringResource(Res.string.server_method_sso_plain)
        LoginMethod.ApiToken -> stringResource(Res.string.server_method_token)
        // Signed in before the app kept track of how.
        null -> null
    }
    return when {
        state.isAdmin && method != null -> stringResource(Res.string.server_note_admin, method)
        state.isAdmin -> stringResource(Res.string.server_role_admin)
        else -> method?.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun lastSyncedText(state: ServerDetailsState): String {
    val at = state.lastSyncedAt ?: return stringResource(Res.string.server_never)
    if (state.connection == ServerConnection.Connected && Clock.System.now() - at < 1.minutes) {
        return stringResource(Res.string.server_just_now)
    }
    return formatSyncMoment(at).replaceFirstChar { it.uppercase() }
}

@Composable
private fun AboutSection(state: ServerDetailsState, details: ServerDetails) {
    val sage = sageTextColor()
    val admin = details.admin.takeIf { state.showAdmin }
    SettingsSection(heading = stringResource(Res.string.server_section_about)) {
        SettingsCard {
            DetailRow(
                icon = Icons.Rounded.Inventory2,
                label = stringResource(Res.string.server_version),
                value = stringResource(Res.string.server_version_value, details.version),
                note = admin?.let {
                    if (it.updateAvailable) stringResource(Res.string.server_version_available, it.latestVersion.orEmpty())
                    else stringResource(Res.string.server_up_to_date)
                },
                noteColor = admin?.let { if (it.updateAvailable) MaterialTheme.colorScheme.error else sage },
            )
            Divider()
            DetailRow(
                icon = Icons.AutoMirrored.Rounded.Login,
                label = stringResource(Res.string.server_sign_in_ways),
                value = details.ssoName.let { sso ->
                    when {
                        details.passwordLogin && sso != null -> stringResource(Res.string.server_ways_password_and, sso)
                        details.passwordLogin -> stringResource(Res.string.server_ways_password)
                        sso != null -> sso
                        else -> stringResource(Res.string.server_ways_tokens)
                    }
                },
            )
            Divider()
            DetailRow(
                icon = Icons.Rounded.PersonAdd,
                label = stringResource(Res.string.server_new_accounts),
                value = stringResource(if (details.allowSignup) Res.string.server_signup_open else Res.string.server_signup_invite),
                note = stringResource(
                    if (details.allowSignup) Res.string.server_signup_open_note else Res.string.server_signup_invite_note
                ),
            )
            details.tokenHours?.let { hours ->
                Divider()
                DetailRow(
                    icon = Icons.Rounded.Timer,
                    label = stringResource(Res.string.server_stay_signed_in),
                    value = pluralStringResource(Res.plurals.server_hours, hours, hours),
                    note = stringResource(
                        if (state.loginMethod == LoginMethod.ApiToken) Res.string.server_stay_note_token
                        else Res.string.server_stay_note
                    ),
                )
            }
        }
    }
}

@Composable
private fun HealthSection(
    state: ServerDetailsState,
    details: ServerDetails,
    admin: AdminDetails,
    onEvent: (ServerDetailsIntent) -> Unit,
) {
    SettingsSection(
        heading = stringResource(Res.string.server_section_health),
        footnote = stringResource(Res.string.server_health_foot),
    ) {
        SettingsCard {
            if (admin.updateAvailable) {
                HealthRow(
                    ok = false,
                    label = stringResource(Res.string.server_health_version),
                    value = stringResource(Res.string.server_update_available),
                    note = stringResource(Res.string.server_update_note, admin.latestVersion.orEmpty(), details.version),
                )
            } else {
                HealthRow(ok = true, label = stringResource(Res.string.server_health_version), value = stringResource(Res.string.server_up_to_date))
            }
            Divider()
            HealthRow(
                ok = admin.emailReady,
                label = stringResource(Res.string.server_email),
                value = stringResource(if (admin.emailReady) Res.string.server_ready else Res.string.server_email_not_set),
                note = if (admin.emailReady) null else stringResource(Res.string.server_email_not_set_note),
                trailing = if (admin.emailReady) {
                    {
                        FilledTonalButton(
                            onClick = { onEvent(ServerDetailsIntent.SendTestClicked) },
                            enabled = state.canSendTestEmail,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) { Text(stringResource(Res.string.server_send_test)) }
                    }
                } else {
                    null
                },
            )
            Divider()
            HealthRow(
                ok = admin.baseUrlSet,
                label = stringResource(Res.string.server_base_url),
                value = stringResource(if (admin.baseUrlSet) Res.string.server_set else Res.string.server_not_set),
                note = if (admin.baseUrlSet) null else stringResource(Res.string.server_base_url_note),
            )
            admin.ssoReady?.let { ready ->
                Divider()
                HealthRow(
                    ok = ready,
                    label = stringResource(Res.string.server_sso),
                    value = if (ready) {
                        details.ssoName?.let { stringResource(Res.string.server_sso_ready, it) } ?: stringResource(Res.string.server_ready)
                    } else {
                        stringResource(Res.string.server_sso_not_ready)
                    },
                    note = if (ready) null else stringResource(Res.string.server_sso_not_ready_note),
                )
            }
        }
    }
}

@Composable
private fun DetailsSection(admin: AdminDetails) {
    val people = listOfNotNull(
        admin.people?.let { pluralStringResource(Res.plurals.server_people_count, it, it) },
        admin.households?.let { pluralStringResource(Res.plurals.server_households_count, it, it) },
        admin.groups?.let { pluralStringResource(Res.plurals.server_groups_count, it, it) },
    ).joinToString(" · ")
    val joins = listOfNotNull(admin.defaultGroup, admin.defaultHousehold).joinToString(" · ")
    val build = listOfNotNull(
        admin.buildId?.take(7),
        admin.scraperVersion,
    ).let { parts ->
        if (parts.size == 2) stringResource(Res.string.server_build_value, parts[0], parts[1]) else parts.firstOrNull()
    }
    val rows = buildList<@Composable () -> Unit> {
        if (people.isNotEmpty()) add { DetailRow(Icons.Rounded.Group, stringResource(Res.string.server_people), people) }
        admin.database?.let { db -> add { DetailRow(Icons.Rounded.Storage, stringResource(Res.string.server_database), databaseName(db)) } }
        if (joins.isNotEmpty()) {
            add {
                DetailRow(
                    Icons.Rounded.Home,
                    stringResource(Res.string.server_new_people_join),
                    joins,
                    note = stringResource(Res.string.server_new_people_note),
                )
            }
        }
        build?.let { add { DetailRow(Icons.Rounded.Build, stringResource(Res.string.server_build), it) } }
    }
    if (rows.isEmpty()) return
    SettingsSection(heading = stringResource(Res.string.server_section_details)) {
        SettingsCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) Divider()
                row()
            }
        }
    }
}

private fun databaseName(raw: String): String = when (raw.lowercase()) {
    "postgres", "postgresql" -> "PostgreSQL"
    "sqlite" -> "SQLite"
    else -> raw
}

@Composable
private fun MaintenanceSection(state: ServerDetailsState, admin: AdminDetails, onOpenPage: (String) -> Unit) {
    val enabled = state.maintenanceEnabled
    val storage = listOfNotNull(
        admin.storageUsed?.let { stringResource(Res.string.server_storage_used, it) },
        admin.unusedImages?.let { pluralStringResource(Res.plurals.server_unused_images, it, it) },
    ).joinToString(" · ").ifEmpty { null }
    val backups = when (val count = admin.backupCount) {
        null -> null
        0 -> stringResource(Res.string.server_backups_none)
        else -> listOfNotNull(
            pluralStringResource(Res.plurals.server_backups_count, count, count),
            admin.newestBackup?.let { stringResource(Res.string.server_backups_newest, formatBackupTime(it)) },
        ).joinToString(" · ")
    }
    SettingsSection(heading = stringResource(Res.string.server_section_maintenance)) {
        SettingsCard {
            LinkRow(
                icon = Icons.Rounded.SdStorage,
                title = stringResource(Res.string.server_storage),
                subtitle = storage,
                enabled = enabled,
                onClick = { onOpenPage(SERVER_STORAGE_PAGE) },
            )
            Divider()
            LinkRow(
                icon = Icons.Rounded.SettingsBackupRestore,
                title = stringResource(Res.string.server_backups),
                subtitle = backups,
                enabled = enabled,
                onClick = { onOpenPage(SERVER_BACKUPS_PAGE) },
            )
        }
    }
}

/** "Dec 14, 3:00 AM", in the server's own time. */
@Composable
internal fun formatBackupTime(at: LocalDateTime): String =
    stringResource(Res.string.common_date_time, at.date.monthDayLabel(), at.time.clockLabel(rememberIs24HourClock()))

// endregion

// region Rows

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** A labelled value: small label over the value, an optional note under it. Read-only. */
@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    note: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    noteColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Icon(icon, contentDescription = null, tint = iconTint)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = noteColor ?: scheme.onSurfaceVariant) }
        }
        trailing?.invoke()
    }
}

/** A health check: a green tick when fine, a warning otherwise. */
@Composable
private fun HealthRow(
    ok: Boolean,
    label: String,
    value: String,
    note: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    DetailRow(
        icon = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
        label = label,
        value = value,
        note = note,
        iconTint = if (ok) sageTextColor() else MaterialTheme.colorScheme.error,
        trailing = trailing,
    )
}

// endregion

// region Email test

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailTestSheet(test: EmailTest, onEvent: (ServerDetailsIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(ServerDetailsIntent.EmailDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        EmailTestForm(test, onEvent, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding())
    }
}

@Composable
private fun EmailTestDialog(test: EmailTest, onEvent: (ServerDetailsIntent) -> Unit) {
    Dialog(
        onDismissRequest = { onEvent(ServerDetailsIntent.EmailDismissed) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            EmailTestForm(test, onEvent, Modifier.padding(24.dp))
        }
    }
}

@Composable
internal fun EmailTestForm(test: EmailTest, onEvent: (ServerDetailsIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val field = rememberTextFieldState(test.to)
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { currentOnEvent(ServerDetailsIntent.EmailChanged(it)) }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.server_email_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(Res.string.server_email_body), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        OutlinedTextField(
            state = field,
            label = { Text(stringResource(Res.string.server_email_to)) },
            enabled = !test.sending,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
            onKeyboardAction = { onEvent(ServerDetailsIntent.EmailSendClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
        test.failure?.let { failure -> EmailFailure(failure) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = { onEvent(ServerDetailsIntent.EmailDismissed) }, enabled = !test.sending) {
                Text(stringResource(Res.string.profile_cancel))
            }
            Button(
                onClick = { onEvent(ServerDetailsIntent.EmailSendClicked) },
                enabled = !test.sending && test.to.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.height(40.dp),
            ) {
                if (test.sending) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    stringResource(
                        when {
                            test.sending -> Res.string.server_email_sending
                            test.failure != null -> Res.string.server_try_again
                            else -> Res.string.server_email_send
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun EmailFailure(failure: EmailTestFailure) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.errorContainer.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Icon(Icons.Rounded.Error, contentDescription = null, tint = scheme.error, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            when (failure) {
                is EmailTestFailure.Rejected -> {
                    Text(stringResource(Res.string.server_email_failed), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = scheme.error)
                    failure.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.error) }
                    Text(stringResource(Res.string.server_email_failed_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                EmailTestFailure.Network -> Text(
                    stringResource(Res.string.server_email_network),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
        }
    }
}

// endregion

@Preview
@Composable
private fun ServerDetailsPreview() = OpenSimmerTheme(darkTheme = false) {
    ServerDetailsScreen(
        state = ServerDetailsState(
            address = "https://mealie.example.com",
            host = "mealie.example.com",
            connection = ServerConnection.Connected,
            details = ServerDetails("3.32.0", passwordLogin = true, ssoName = null, allowSignup = false, tokenHours = 48, admin = null),
            accountName = "Robin Vale",
        ),
        onEvent = {},
        onBack = {},
        onSwitchServer = {},
        onOpenPage = {},
        snackbar = remember { SnackbarHostState() },
    )
}
