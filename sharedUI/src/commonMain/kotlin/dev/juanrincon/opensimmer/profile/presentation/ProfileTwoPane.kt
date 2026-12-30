package dev.juanrincon.opensimmer.profile.presentation

import dev.juanrincon.opensimmer.search.presentation.SearchButton
import dev.juanrincon.opensimmer.server.presentation.ServerPane
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import dev.juanrincon.opensimmer.profile.presentation.components.CollapsedProfileBar
import dev.juanrincon.opensimmer.profile.presentation.components.ProfileHero
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileStatus
import opensimmer.shared.generated.resources.profile_settings_label
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.rememberAppVersion
import dev.juanrincon.opensimmer.profile.presentation.components.SectionHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SectionListItem
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_section_about_sub
import opensimmer.shared.generated.resources.profile

/** How [ProfileTwoPaneLayout] sized and coloured its panes, for the entries drawn inside them. */
internal class ProfilePaneStyle(
    val desktop: Boolean,
    val listColor: Color,
    val listPadding: PaddingValues,
    /** Sub-panes (e.g. Offline recipes' Undo) show their snackbars over the detail pane's corner. */
    val snackbar: SnackbarHostState,
)

internal val LocalProfilePaneStyle = staticCompositionLocalOf<ProfilePaneStyle> {
    error("Profile's panes are only drawn inside ProfileTwoPaneLayout")
}

/**
 * The foldable and desktop layout: account and section list on the left, the selected section's
 * rows (or an open sub-screen) on the right. Drawn by
 * [dev.juanrincon.opensimmer.profile.presentation.navigation.ProfileTwoPaneSceneStrategy] around the
 * list entry and the detail entry.
 */
@Composable
internal fun ProfileTwoPaneLayout(
    listPane: @Composable () -> Unit,
    detailPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paneSnackbar = remember { SnackbarHostState() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.BottomEnd) {
                SnackbarHost(paneSnackbar, Modifier.widthIn(max = 360.dp))
            }
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            // The designs draw the list at 424dp (foldable) and 440dp (desktop) in 1100-1440dp windows;
            // in a narrower window it shrinks so the detail pane keeps enough room.
            val desktop = maxWidth >= 1000.dp
            val listWidth = (maxWidth * 0.42f).coerceIn(340.dp, if (desktop) 440.dp else 424.dp)
            val detailPadding = if (desktop) 48.dp else 24.dp
            // Desktop tints the list pane and rules it off; the foldable leaves both panes on the page.
            val listColor = if (desktop) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.background
            val listPadding = if (desktop) {
                PaddingValues(start = 32.dp, end = 24.dp, top = 24.dp, bottom = 16.dp)
            } else {
                PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)
            }
            val style = ProfilePaneStyle(desktop, listColor, listPadding, paneSnackbar)
            CompositionLocalProvider(LocalProfilePaneStyle provides style) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(listWidth).fillMaxHeight()) { listPane() }
                    if (desktop) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = detailPadding, vertical = 24.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            detailPane()
                        }
                    }
                }
            }
        }
    }
}

/** The list pane: hero, account actions and the section list, with [selected] highlighted. */
@Composable
internal fun ProfileListPane(
    state: ProfileState,
    selected: ProfileSection,
    onSectionSelected: (ProfileSection) -> Unit,
    onIntent: (ProfileIntent) -> Unit,
) {
    val style = LocalProfilePaneStyle.current
    val highlighted = state.sections.firstOrNull { it.section == selected } ?: state.sections.firstOrNull()
    ListPane(
        state = state,
        selected = highlighted?.section,
        onSectionSelected = onSectionSelected,
        onIntent = onIntent,
        color = style.listColor,
        contentPadding = style.listPadding,
        desktop = style.desktop,
        appVersion = rememberAppVersion(),
        modifier = Modifier.fillMaxSize(),
    )
}

/** A section's header and rows in the detail pane. */
@Composable
internal fun ProfileSectionPane(
    section: ProfileSection,
    state: ProfileState,
    onIntent: (ProfileIntent) -> Unit,
    onWhatsNew: () -> Unit,
) {
    val appVersion = rememberAppVersion()
    val entry = state.sections.firstOrNull { it.section == section } ?: state.sections.firstOrNull() ?: return
    SectionHeader(entry.section, entry.section.subtitle(state, appVersion))
    SectionBody(entry.section, entry.rows, state, onIntent, onWhatsNew)
}

/** An open setting in the detail pane, under [section]'s breadcrumb. */
@Composable
internal fun ProfileSubPane(
    row: ProfileRow,
    section: ProfileSection?,
    state: ProfileState,
    onBack: () -> Unit,
    onInvite: () -> Unit = {},
    onOpenWeb: (String) -> Unit = {},
    onSwitchServer: () -> Unit = {},
) {
    SubPane(row, section, state, LocalProfilePaneStyle.current.snackbar, onBack, onInvite, onOpenWeb, onSwitchServer)
}

/** The hero, account actions and section list, with the compact account bar once the hero scrolls away. */
@Composable
private fun ListPane(
    state: ProfileState,
    selected: ProfileSection?,
    onSectionSelected: (ProfileSection) -> Unit,
    onIntent: (ProfileIntent) -> Unit,
    color: Color,
    contentPadding: PaddingValues,
    desktop: Boolean,
    appVersion: String,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val account = state.heroAccount
    val direction = LocalLayoutDirection.current
    val top = contentPadding.calculateTopPadding()
    val start = contentPadding.calculateStartPadding(direction)
    val end = contentPadding.calculateEndPadding(direction)
    val barHeight = if (desktop) 88.dp else 64.dp
    var heroHeight by remember { mutableIntStateOf(0) }
    val collapseAt = with(LocalDensity.current) { (top - barHeight).roundToPx() }
    val collapsed by remember(collapseAt) {
        derivedStateOf { heroHeight > 0 && scrollState.value >= heroHeight + collapseAt }
    }
    Box(modifier.background(color)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(contentPadding),
        ) {
            if (account != null) {
                ProfileHero(
                    account = account,
                    canEdit = state.isOnline,
                    onChangePhoto = { onIntent(ProfileIntent.OnEditProfileClicked) },
                    fadeTo = color,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.onSizeChanged { heroHeight = it.height },
                )
            } else {
                ProfileTitle()
            }
            ProfileSummary(state, onIntent)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.profile_settings_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                state.sections.forEach { entry ->
                    SectionListItem(
                        section = entry.section,
                        state = state,
                        selected = entry.section == selected,
                        onClick = { onSectionSelected(entry.section) },
                    )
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
        if (account != null) {
            // The foldable bar sits within the list's margins; the desktop one spans the whole pane.
            AnimatedVisibility(
                visible = collapsed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = if (desktop) Modifier else Modifier.padding(start = start, end = end),
            ) {
                CollapsedProfileBar(
                    account = account,
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                    minHeight = barHeight,
                    contentPadding = if (desktop) PaddingValues(start = start, end = end + 56.dp, top = 32.dp, bottom = 8.dp)
                    else PaddingValues(start = 16.dp, end = 56.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
        SearchButton(Modifier.align(Alignment.TopEnd).padding(top = if (desktop) 32.dp else 20.dp, end = end + 4.dp))
        if (state.status == ProfileStatus.Loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(start = if (desktop) 0.dp else start, end = if (desktop) 0.dp else end))
        }
    }
}

@Composable
private fun SubPane(
    row: ProfileRow,
    section: ProfileSection?,
    state: ProfileState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onSwitchServer: () -> Unit,
) {
    // Edit profile brings its own header (under "Account") and back handling.
    if (row == ProfileRow.EditProfile) {
        EditProfilePaneRoute(onBack = onBack)
        return
    }
    val breadcrumb = section?.title() ?: stringResource(Res.string.profile)
    // Offline recipes also brings its own: its saved list opens in this pane, under its own header.
    if (row == ProfileRow.OfflineRecipes) {
        OfflineRecipesPaneRoute(breadcrumb = breadcrumb, onBack = onBack, snackbar = snackbar)
        return
    }
    // So does Server details: Storage and Backups open inside this pane.
    if (row == ProfileRow.ServerStatus) {
        ServerPane(breadcrumb = breadcrumb, onBack = onBack, onSwitchServer = onSwitchServer, snackbar = snackbar)
        return
    }
    // So does Group settings: AI prompts and the prompt editor open inside this pane.
    if (row == ProfileRow.GroupSettings) {
        GroupSettingsPane(breadcrumb = breadcrumb, onBack = onBack, snackbar = snackbar)
        return
    }
    // So do Licenses: a project's license opens inside this pane.
    if (row == ProfileRow.Licenses) {
        LicensesPaneRoute(breadcrumb = breadcrumb, onBack = onBack)
        return
    }
    SubScreenHeader(breadcrumb = breadcrumb, title = row.title(state), onBack = onBack)
    when (row) {
        ProfileRow.SendFeedback -> {
            SendFeedbackPaneRoute(snackbar = snackbar)
        }
        ProfileRow.Appearance -> {
            AppearancePaneRoute()
        }
        ProfileRow.StartScreen -> {
            StartScreenPaneRoute()
        }
        ProfileRow.Amounts -> {
            AmountsPaneRoute()
        }
        ProfileRow.Reminders -> {
            RemindersPaneRoute()
        }
        ProfileRow.HouseholdSettings -> {
            HouseholdSettingsPaneRoute(snackbar = snackbar)
        }
        ProfileRow.Members -> {
            MembersPaneRoute(snackbar = snackbar, onInvite = onInvite, onOpenWeb = onOpenWeb)
        }
        else -> {
            ComingSoon(Modifier.fillMaxWidth().heightIn(min = 360.dp))
        }
    }
}

