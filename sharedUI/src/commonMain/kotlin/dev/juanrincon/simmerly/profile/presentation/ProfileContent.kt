package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.juanrincon.simmerly.core.presentation.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.navigation.isProfileTwoPane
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
 * The Profile tab. A phone gets one scrolling column with sub-screens pushed on top; from Medium
 * width up it is a section list beside the selected section, with sub-screens opening in the
 * detail pane. [sub] (a [ProfileRow] name) is the only navigation state, so folding or resizing
 * keeps the open screen.
 */
@OptIn(ExperimentalSerializationApi::class)
@Composable
fun ProfileContent(
    modifier: Modifier = Modifier,
    onAtRootChanged: (Boolean) -> Unit = {},
    viewModel: ProfileScreenViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val twoPane = isProfileTwoPane()
    val backStack = rememberNavBackStack(
        configuration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) { subclassesOfSealed<ProfileDestinations>() }
            }
        },
        ProfileDestinations.Home,
    )
    val sub = (backStack.lastOrNull() as? ProfileDestinations.Sub)?.row
    val openSub: (String) -> Unit = { row ->
        backStack.removeAll { it is ProfileDestinations.Sub }
        backStack.add(ProfileDestinations.Sub(row))
    }
    val closeSub: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }
    var sectionName by rememberSaveable { mutableStateOf(ProfileSection.Device.name) }
    var inviteOpen by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val serverAddress = state.server?.address.orEmpty()

    LaunchedEffect(sub, twoPane) { onAtRootChanged(sub == null || twoPane) }
    // Pages deeper inside a setting are phone screens; two panes show them inside the row's pane.
    LaunchedEffect(twoPane) {
        if (twoPane) backStack.removeAll { it is ProfileDestinations.Sub && it.page != null }
    }
    LaunchedEffect(viewModel, serverAddress) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                // Invite opens over the profile (a sheet or dialog) rather than as a sub-screen.
                is ProfileSideEffect.OpenRow -> if (effect.row == ProfileRow.Invite) {
                    inviteOpen = true
                } else {
                    openSub(effect.row.name)
                    if (effect.row != ProfileRow.EditProfile) {
                        sectionName = effect.row.section.name
                    }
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

    val subRow = sub?.let { name -> ProfileRow.entries.firstOrNull { it.name == name } }
    val onIntent = viewModel::onEvent
    val onWhatsNew = {
        state.server?.latestVersion?.let {
            runCatching {
                uriHandler.openUri("https://github.com/mealie-recipes/mealie/releases/tag/v${it.trimStart('v')}")
            }
        }
        Unit
    }

    Box(modifier.fillMaxSize()) {
        if (twoPane) {
            ProfileTwoPane(
                state = state,
                selectedSection = ProfileSection.entries.firstOrNull { it.name == sectionName }
                    ?: ProfileSection.Device,
                onSectionSelected = {
                    sectionName = it.name
                    backStack.removeAll { key -> key is ProfileDestinations.Sub }
                },
                subRow = subRow,
                onCloseSub = closeSub,
                onIntent = onIntent,
                onWhatsNew = onWhatsNew,
            )
        } else {
            // A NavDisplay, rather than swapping composables, so the predictive back gesture
            // shows the screen underneath.
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize(),
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = entryProvider {
                    entry<ProfileDestinations.Home> {
                        ProfileCompact(state = state, onIntent = onIntent, onWhatsNew = onWhatsNew)
                    }
                    entry<ProfileDestinations.Sub> { key ->
                        ProfileRow.entries.firstOrNull { it.name == key.row }?.let {
                            ProfileSubScreen(
                                row = it,
                                page = key.page,
                                onBack = closeSub,
                                onOpenPage = { page -> backStack.add(ProfileDestinations.Sub(key.row, page)) },
                            )
                        }
                    }
                },
            )
        }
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

/** A full-window sub-screen on a phone. */
@Composable
internal fun ProfileSubScreen(
    row: ProfileRow,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    page: String? = null,
    onOpenPage: (String) -> Unit = {},
) {
    if (row == ProfileRow.OfflineRecipes && page == OFFLINE_SAVED_PAGE) {
        SavedRecipesScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.Appearance) {
        AppearanceScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.EditProfile) {
        EditProfileScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.StartScreen) {
        StartScreenScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.Amounts) {
        AmountsScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.Reminders) {
        RemindersScreen(onBack = onBack, modifier = modifier)
    } else if (row == ProfileRow.OfflineRecipes) {
        OfflineRecipesScreen(onBack = onBack, onSeeAll = { onOpenPage(OFFLINE_SAVED_PAGE) }, modifier = modifier)
    } else {
        SubScreenScaffold(title = row.title(ProfileState()), onBack = onBack, modifier = modifier.fillMaxSize()) { padding ->
            ComingSoon(row, Modifier.padding(padding).fillMaxSize().padding(16.dp))
        }
    }
}

/** The [ProfileDestinations.Sub.page] of Offline recipes' saved list. */
private const val OFFLINE_SAVED_PAGE = "saved"

@Composable
internal fun ComingSoon(row: ProfileRow, modifier: Modifier = Modifier) {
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
