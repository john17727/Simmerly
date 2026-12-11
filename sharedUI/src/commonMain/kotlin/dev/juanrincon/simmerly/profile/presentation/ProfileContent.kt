package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.lifecycle.ViewModelStoreOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.profile.presentation.navigation.ProfileTwoPaneSceneStrategy
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSection
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSideEffect
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

/**
 * The Profile tab's destinations. A phone gets one scrolling column ([ProfileDestinations.Home])
 * with settings pushed on top; from Medium width up [ProfileTwoPaneSceneStrategy] lays it out as a
 * section list beside the selected section, with settings opening in the detail pane. Both layouts
 * share [backStack], this tab's own stack, so folding or resizing keeps the open screen.
 *
 * Every entry shares one [ProfileScreenViewModel], kept in [viewModelStoreOwner] (the signed-in
 * app's) rather than in any one entry. Pair with [ProfileBackStackEffect], which keeps the stack
 * right for the window width.
 */
fun EntryProviderScope<NavKey>.profileSection(
    backStack: NavBackStack<NavKey>,
    twoPane: Boolean,
    viewModelStoreOwner: ViewModelStoreOwner,
) {
    entry<ProfileDestinations.Home>(
        metadata = ProfileTwoPaneSceneStrategy.listPane(
            detailPlaceholder = {
                val viewModel = profileViewModel(viewModelStoreOwner)
                val state by viewModel.stateFlow.collectAsState()
                ProfileSectionPane(DEFAULT_SECTION, state, viewModel::onEvent, rememberOnWhatsNew(state))
            }
        )
    ) {
        ProfileHome(backStack, twoPane, profileViewModel(viewModelStoreOwner))
    }
    entry<ProfileDestinations.Section>(
        metadata = ProfileTwoPaneSceneStrategy.detailPane()
    ) { key ->
        val viewModel = profileViewModel(viewModelStoreOwner)
        val state by viewModel.stateFlow.collectAsState()
        val section = ProfileSection.entries.firstOrNull { it.name == key.name } ?: DEFAULT_SECTION
        ProfileSectionPane(section, state, viewModel::onEvent, rememberOnWhatsNew(state))
    }
    entry<ProfileDestinations.Sub>(
        metadata = ProfileTwoPaneSceneStrategy.detailPane()
    ) { key ->
        val row = ProfileRow.entries.firstOrNull { it.name == key.row } ?: return@entry
        val closeSub = { backStack.closeProfileSub() }
        if (twoPane) {
            val state by profileViewModel(viewModelStoreOwner).stateFlow.collectAsState()
            ProfileSubPane(
                row = row,
                section = backStack.selectedProfileSection().takeIf { row != ProfileRow.EditProfile },
                state = state,
                onBack = closeSub,
            )
        } else {
            ProfileSubScreen(
                row = row,
                page = key.page,
                onBack = closeSub,
                onOpenPage = { page -> backStack.add(ProfileDestinations.Sub(key.row, page)) },
            )
        }
    }
}

/**
 * Keeps Profile's [backStack] right for the window width, even while another tab is showing:
 * section keys only belong beside the list, and pages deeper inside a setting only on a phone.
 */
@Composable
fun ProfileBackStackEffect(backStack: NavBackStack<NavKey>, twoPane: Boolean) {
    LaunchedEffect(twoPane) {
        if (twoPane) {
            // Pages deeper inside a setting are phone screens; two panes show them inside the row's pane.
            backStack.removeAll { it is ProfileDestinations.Sub && it.page != null }
            // A setting opened on a phone shows under its own section once there's room for the list.
            val open = backStack.filterIsInstance<ProfileDestinations.Sub>().lastOrNull()
                ?.let { key -> ProfileRow.entries.firstOrNull { it.name == key.row } }
            if (open != null && open != ProfileRow.EditProfile && open.section != DEFAULT_SECTION &&
                backStack.none { it is ProfileDestinations.Section }
            ) {
                val at = backStack.indexOfFirst { it is ProfileDestinations.Sub }
                backStack.add(at, ProfileDestinations.Section(open.section.name))
            }
        } else {
            // A phone shows every section in one column.
            backStack.removeAll { it is ProfileDestinations.Section }
        }
    }
}

/** Whether Profile is at its root: nothing open on a phone; always beside the list on two panes. */
fun List<NavKey>.isProfileAtRoot(twoPane: Boolean): Boolean =
    twoPane || none { it is ProfileDestinations.Sub }

/**
 * The account and settings: the list pane on two panes, the whole column on a phone. Also hosts
 * what the rows open over the profile (Invite, the sign-out confirmation) and the links they follow.
 */
@Composable
private fun ProfileHome(
    backStack: NavBackStack<NavKey>,
    twoPane: Boolean,
    viewModel: ProfileScreenViewModel,
) {
    val state by viewModel.stateFlow.collectAsState()
    val onIntent = viewModel::onEvent
    val onWhatsNew = rememberOnWhatsNew(state)
    var inviteOpen by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val serverAddress = state.server?.address.orEmpty()

    LaunchedEffect(viewModel, serverAddress, twoPane) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                // Invite opens over the profile (a sheet or dialog) rather than as a sub-screen.
                is ProfileSideEffect.OpenRow -> if (effect.row == ProfileRow.Invite) {
                    inviteOpen = true
                } else {
                    backStack.openProfileSub(effect.row, twoPane)
                }
                is ProfileSideEffect.OpenWeb -> {
                    val path = effect.path
                    runCatching {
                        uriHandler.openUri(if (path.startsWith("http")) path else serverAddress + path)
                    }
                }
            }
        }
    }

    if (twoPane) {
        ProfileListPane(
            state = state,
            selected = backStack.selectedProfileSection(),
            onSectionSelected = { backStack.selectProfileSection(it) },
            onIntent = onIntent,
        )
    } else {
        ProfileCompact(state = state, onIntent = onIntent, onWhatsNew = onWhatsNew)
    }

    if (inviteOpen) {
        InviteModal(asSheet = !twoPane, onDismiss = { inviteOpen = false })
    }

    if (state.confirmSignOut) {
        AlertDialog(
            onDismissRequest = { onIntent(ProfileIntent.OnSignOutDismissed) },
            title = { Text(stringResource(Res.string.profile_sign_out_title)) },
            text = { Text(stringResource(Res.string.profile_sign_out_body)) },
            confirmButton = {
                TextButton(onClick = { onIntent(ProfileIntent.OnSignOutConfirmed) }) {
                    Text(stringResource(Res.string.profile_sign_out_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(ProfileIntent.OnSignOutDismissed) }) {
                    Text(stringResource(Res.string.profile_cancel))
                }
            },
        )
    }
}

@Composable
private fun profileViewModel(owner: ViewModelStoreOwner): ProfileScreenViewModel =
    koinViewModel(viewModelStoreOwner = owner)

/** Opens the release notes for the server's latest Mealie version. */
@Composable
private fun rememberOnWhatsNew(state: ProfileState): () -> Unit {
    val uriHandler = LocalUriHandler.current
    return {
        state.server?.latestVersion?.let {
            runCatching {
                uriHandler.openUri("https://github.com/mealie-recipes/mealie/releases/tag/v${it.trimStart('v')}")
            }
        }
    }
}

/** The section open beside the list; [DEFAULT_SECTION] when none was picked. */
private fun List<NavKey>.selectedProfileSection(): ProfileSection =
    filterIsInstance<ProfileDestinations.Section>().lastOrNull()
        ?.let { key -> ProfileSection.entries.firstOrNull { it.name == key.name } }
        ?: DEFAULT_SECTION

private fun NavBackStack<NavKey>.selectProfileSection(section: ProfileSection) {
    removeAll { it is ProfileDestinations.Section || it is ProfileDestinations.Sub }
    if (section != DEFAULT_SECTION) add(ProfileDestinations.Section(section.name))
}

private fun NavBackStack<NavKey>.openProfileSub(row: ProfileRow, twoPane: Boolean) {
    // Two panes show the setting under its own section; Edit profile belongs to none.
    if (twoPane && row != ProfileRow.EditProfile && row.section != selectedProfileSection()) {
        selectProfileSection(row.section)
    }
    removeAll { it is ProfileDestinations.Sub }
    add(ProfileDestinations.Sub(row.name))
}

private fun NavBackStack<NavKey>.closeProfileSub() {
    if (size > 1) removeLastOrNull()
}

/** A full-window sub-screen on a phone. */
@Composable
internal fun ProfileSubScreen(
    row: ProfileRow,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    page: String? = null,
    onOpenPage: (String) -> Unit = {},
) {
    when (row) {
        ProfileRow.OfflineRecipes if page == OFFLINE_SAVED_PAGE -> {
            SavedRecipesScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Appearance -> {
            AppearanceScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.EditProfile -> {
            EditProfileScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.StartScreen -> {
            StartScreenScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Amounts -> {
            AmountsScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Reminders -> {
            RemindersScreen(onBack = onBack, modifier = modifier)
        }
        ProfileRow.OfflineRecipes -> {
            OfflineRecipesScreen(
                onBack = onBack,
                onSeeAll = { onOpenPage(OFFLINE_SAVED_PAGE) },
                modifier = modifier
            )
        }
        else -> {
            SubScreenScaffold(
                title = row.title(ProfileState()),
                onBack = onBack,
                modifier = modifier.fillMaxSize()
            ) { padding ->
                ComingSoon(Modifier.padding(padding).fillMaxSize().padding(16.dp))
            }
        }
    }
}

/** The section the two-pane layout shows while none is picked. */
private val DEFAULT_SECTION = ProfileSection.Device

/** The [ProfileDestinations.Sub.page] of Offline recipes' saved list. */
private const val OFFLINE_SAVED_PAGE = "saved"

@Composable
internal fun ComingSoon(modifier: Modifier = Modifier) {
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(Res.string.profile_coming_soon_label), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.profile_coming_soon_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
