package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.supportsHaptics
import dev.juanrincon.simmerly.core.presentation.rememberAppVersion
import dev.juanrincon.simmerly.profile.presentation.components.AccountActions
import dev.juanrincon.simmerly.profile.presentation.components.AccountHeader
import dev.juanrincon.simmerly.profile.presentation.components.OfflineBanner
import dev.juanrincon.simmerly.profile.presentation.components.ProfileErrorCard
import dev.juanrincon.simmerly.profile.presentation.components.ProfileHeaderSkeleton
import dev.juanrincon.simmerly.profile.presentation.components.SettingsRows
import dev.juanrincon.simmerly.profile.presentation.components.SettingsRowsSkeleton
import dev.juanrincon.simmerly.profile.presentation.components.StatTiles
import dev.juanrincon.simmerly.profile.presentation.components.UpdateBanner
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSection
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileStatus
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.profile_section_about_sub
import simmerly.shared.generated.resources.profile

/** The phone layout: the account, then every section in one scrolling column. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileCompact(
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    onWhatsNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appVersion = rememberAppVersion()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(state.account?.name ?: stringResource(Res.string.profile)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            ProfileTop(state, onIntent, nameInTitle = true)
            state.sections.forEach { section ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(section.section.icon(), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            section.section.title(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        section.section.subtitle(state, appVersion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SectionBody(section.section, section.rows, state, onIntent, onWhatsNew)
                }
            }
            Text(
                stringResource(Res.string.profile_section_about_sub, appVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Offline banner and the account block, or their loading and error stand-ins. */
@Composable
internal fun ProfileTop(
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    /** The phone shows the name as the app bar title, so the header leads with the username. */
    nameInTitle: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (state.status == ProfileStatus.Offline) {
            OfflineBanner(
                syncedAt = state.server?.lastSyncedAt?.let { formatSyncMoment(it) },
                onRetry = { onIntent(ProfileIntent.OnRefresh) },
            )
        }
        when (state.status) {
            ProfileStatus.Loading -> if (state.account == null) ProfileHeaderSkeleton()
            ProfileStatus.Error -> ProfileErrorCard(
                detail = listOfNotNull(state.errorDetail, state.server?.host).joinToString(" · "),
                onRetry = { onIntent(ProfileIntent.OnRefresh) },
            )
            else -> Unit
        }
        val account = state.account
        if (account != null && state.status != ProfileStatus.Error) {
            AccountHeader(account, showName = !nameInTitle)
            AccountActions(
                showInvite = state.permissions.canInvite,
                enabled = state.isOnline,
                onEdit = { onIntent(ProfileIntent.OnEditProfileClicked) },
                onInvite = { onIntent(ProfileIntent.OnInviteClicked) },
            )
            state.stats?.let { StatTiles(it) }
        }
    }
}

/** The update banner (Server only) and the section's rows, or skeleton rows while loading. */
@Composable
internal fun SectionBody(
    section: ProfileSection,
    rows: List<dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow>,
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    onWhatsNew: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (section == ProfileSection.Server && state.showUpdate) {
            UpdateBanner(
                latestVersion = state.server?.latestVersion.orEmpty().trimStart('v'),
                currentVersion = state.server?.version.orEmpty().trimStart('v'),
                onDismiss = { onIntent(ProfileIntent.OnUpdateDismissed) },
                onWhatsNew = onWhatsNew,
            )
        }
        val loadingServerBacked = state.status == ProfileStatus.Loading && state.account == null &&
            (section == ProfileSection.Household || section == ProfileSection.Group)
        if (loadingServerBacked) {
            SettingsRowsSkeleton(count = rows.size.coerceAtMost(4))
        } else {
            SettingsRows(
                rows = rows,
                state = state,
                showHaptics = supportsHaptics,
                onClick = { onIntent(ProfileIntent.OnRowClicked(it)) },
                onToggle = { row, value -> onIntent(ProfileIntent.OnSettingToggled(row, value)) },
            )
        }
    }
}
