package dev.juanrincon.opensimmer.profile.presentation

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.profile.presentation.components.CollapsedProfileBar
import dev.juanrincon.opensimmer.profile.presentation.components.ProfileHero
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileAccount
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.supportsHaptics
import dev.juanrincon.opensimmer.core.presentation.rememberAppVersion
import dev.juanrincon.opensimmer.profile.presentation.components.AccountActions
import dev.juanrincon.opensimmer.profile.presentation.components.OfflineBanner
import dev.juanrincon.opensimmer.profile.presentation.components.ProfileErrorCard
import dev.juanrincon.opensimmer.profile.presentation.components.ProfileHeaderSkeleton
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsRows
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsRowsSkeleton
import dev.juanrincon.opensimmer.profile.presentation.components.StatTiles
import dev.juanrincon.opensimmer.profile.presentation.components.UpdateBanner
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileState
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileStatus
import dev.juanrincon.opensimmer.search.presentation.SearchButton
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_section_about_sub
import opensimmer.shared.generated.resources.profile

/**
 * The phone layout: the account hero, then every section in one scrolling column. The hero runs
 * edge to edge under the status bar, and a compact account bar replaces it once it scrolls away.
 */
@Composable
fun ProfileCompact(
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    onWhatsNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appVersion = rememberAppVersion()
    val scrollState = rememberScrollState()
    val account = state.heroAccount
    Scaffold(modifier = modifier.fillMaxSize(), containerColor = MaterialTheme.colorScheme.background) { padding ->
        val direction = LocalLayoutDirection.current
        val statusBar = padding.calculateTopPadding()
        var heroHeight by remember { mutableIntStateOf(0) }
        val barHeight = with(LocalDensity.current) { (statusBar + 64.dp).roundToPx() }
        val collapsed by remember(barHeight) {
            derivedStateOf { heroHeight > 0 && scrollState.value >= heroHeight - barHeight }
        }
        Box(
            Modifier.fillMaxSize().padding(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction),
                bottom = padding.calculateBottomPadding(),
            ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(bottom = 24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    if (account != null) {
                        ProfileHero(
                            account = account,
                            canEdit = state.isOnline,
                            onChangePhoto = { onIntent(ProfileIntent.OnEditProfileClicked) },
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = statusBar + 48.dp, bottom = 24.dp),
                            modifier = Modifier.onSizeChanged { heroHeight = it.height },
                        )
                    } else {
                        ProfileTitle(Modifier.padding(start = 16.dp, end = 16.dp, top = statusBar + 12.dp))
                    }
                    ProfileSummary(state, onIntent, Modifier.padding(horizontal = 16.dp))
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    state.sections.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(section.section.icon(), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    section.section.title(),
                                    style = MaterialTheme.typography.titleSmall,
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
            if (account != null) {
                AnimatedVisibility(visible = collapsed, enter = fadeIn(), exit = fadeOut()) {
                    CollapsedProfileBar(
                        account = account,
                        contentPadding = PaddingValues(start = 16.dp, end = 56.dp, top = statusBar + 8.dp, bottom = 8.dp),
                    )
                }
            }
            if (!collapsed || account == null) {
                // Keeps the status bar legible over whatever is scrolling beneath it.
                val tint = if (account != null) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.background
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(statusBar)
                        .graphicsLayer { alpha = (scrollState.value / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f) }
                        .background(tint),
                )
            }
            SearchButton(Modifier.align(Alignment.TopEnd).padding(top = statusBar + 8.dp, end = 4.dp))
            if (state.status == ProfileStatus.Loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = statusBar))
            }
        }
    }
}

/** The account to put in the hero; none while the first load runs or after it fails. */
internal val ProfileState.heroAccount: ProfileAccount?
    get() = account.takeIf { status != ProfileStatus.Error }

/** The plain screen title that stands in for the hero when there is no account to show. */
@Composable
internal fun ProfileTitle(modifier: Modifier = Modifier) {
    Text(stringResource(Res.string.profile), style = MaterialTheme.typography.headlineLarge, modifier = modifier)
}

/** What follows the hero: the offline banner, the account actions and stats, or loading and error stand-ins. */
@Composable
internal fun ProfileSummary(
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier) {
        if (state.status == ProfileStatus.Offline) {
            OfflineBanner(
                syncedAt = state.server?.lastSyncedAt?.let { formatSyncMoment(it) },
                onRetry = { onIntent(ProfileIntent.OnRefresh) },
            )
        }
        when (state.status) {
            ProfileStatus.Loading -> if (state.account == null) ProfileHeaderSkeleton()
            ProfileStatus.Error -> ProfileErrorCard(
                detail = listOfNotNull(state.errorDetail?.asString(), state.server?.host).joinToString(" · "),
                onRetry = { onIntent(ProfileIntent.OnRefresh) },
            )
            else -> Unit
        }
        if (state.heroAccount != null) {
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
    rows: List<dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow>,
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
