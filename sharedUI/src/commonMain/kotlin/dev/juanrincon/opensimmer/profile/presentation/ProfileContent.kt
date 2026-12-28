package dev.juanrincon.opensimmer.profile.presentation

import dev.juanrincon.opensimmer.server.presentation.SERVER_BACKUPS_PAGE
import dev.juanrincon.opensimmer.server.presentation.SERVER_STORAGE_PAGE
import dev.juanrincon.opensimmer.server.presentation.ServerBackupsRoute
import dev.juanrincon.opensimmer.server.presentation.ServerDetailsRoute
import dev.juanrincon.opensimmer.server.presentation.ServerStorageRoute
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.core.presentation.navigation.isProfileTwoPane
import dev.juanrincon.opensimmer.profile.presentation.navigation.ProfileTwoPaneSceneStrategy
import dev.juanrincon.opensimmer.profile.presentation.navigation.rememberProfileTwoPaneSceneStrategy
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSideEffect
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

/**
 * The Profile tab. A phone gets one scrolling column with sub-screens pushed on top; from Medium
 * width up [ProfileTwoPaneSceneStrategy] lays it out as a section list beside the selected section,
 * with sub-screens opening in the detail pane. Both layouts share one back stack, so folding or
 * resizing keeps the open screen.
 */
@OptIn(ExperimentalSerializationApi::class)
@Composable
fun ProfileContent(
    modifier: Modifier = Modifier,
    onAtRootChanged: (Boolean) -> Unit = {},
    /** The group's settings, asked for by another tab. */
    request: AppNavRequest.OpenGroupSettings? = null,
    onRequestHandled: () -> Unit = {},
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
    val sub = backStack.filterIsInstance<ProfileDestinations.Sub>().lastOrNull()?.row
    val selectedSection = backStack.filterIsInstance<ProfileDestinations.Section>().lastOrNull()
        ?.let { key -> ProfileSection.entries.firstOrNull { it.name == key.name } }
        ?: DEFAULT_SECTION
    val selectSection: (ProfileSection) -> Unit = { section ->
        backStack.removeAll { it is ProfileDestinations.Section || it is ProfileDestinations.Sub }
        if (section != DEFAULT_SECTION) backStack.add(ProfileDestinations.Section(section.name))
    }
    val openSub: (ProfileRow) -> Unit = { row ->
        // Two panes show the setting under its own section; Edit profile belongs to none.
        if (twoPane && row != ProfileRow.EditProfile && row.section != selectedSection) {
            selectSection(row.section)
        }
        backStack.removeAll { it is ProfileDestinations.Sub }
        backStack.add(ProfileDestinations.Sub(row.name))
    }
    val closeSub: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }
    var inviteOpen by rememberSaveable { mutableStateOf(false) }
    // Switch server is a dialog on two panes; a phone gives it the whole screen as a sub-screen.
    var switchOpen by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val serverAddress = state.server?.address.orEmpty()
    val openWeb: (String) -> Unit = { path ->
        runCatching { uriHandler.openUri(if (path.startsWith("http")) path else serverAddress + path) }
    }
    val openInvite = { inviteOpen = true }

    LaunchedEffect(sub, twoPane) { onAtRootChanged(sub == null || twoPane) }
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
            // Switch server is a dialog here, not a pane.
            if (backStack.removeAll { it is ProfileDestinations.Sub && it.row == ProfileRow.SwitchServer.name }) {
                switchOpen = true
            }
        } else {
            // A phone shows every section in one column.
            backStack.removeAll { it is ProfileDestinations.Section }
            if (switchOpen) {
                switchOpen = false
                openSub(ProfileRow.SwitchServer)
            }
        }
    }
    LaunchedEffect(request) {
        if (request != null) {
            openSub(ProfileRow.GroupSettings)
            onRequestHandled()
        }
    }
    LaunchedEffect(viewModel, serverAddress, twoPane) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                // Invite opens over the profile (a sheet or dialog) rather than as a sub-screen.
                is ProfileSideEffect.OpenRow -> when {
                    effect.row == ProfileRow.Invite -> inviteOpen = true
                    effect.row == ProfileRow.SwitchServer && twoPane -> switchOpen = true
                    else -> openSub(effect.row)
                }
                is ProfileSideEffect.OpenWeb -> openWeb(effect.path)
            }
        }
    }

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
        // A NavDisplay in both layouts, so the predictive back gesture shows the screen underneath
        // and the two-pane scene comes from the back stack rather than a separate code path.
        NavDisplay(
            backStack = backStack,
            sceneStrategies = listOf(rememberProfileTwoPaneSceneStrategy()),
            modifier = Modifier.fillMaxSize(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<ProfileDestinations.Home>(
                    metadata = ProfileTwoPaneSceneStrategy.listPane(
                        detailPlaceholder = {
                            ProfileSectionPane(DEFAULT_SECTION, state, onIntent, onWhatsNew)
                        }
                    )
                ) {
                    if (twoPane) {
                        ProfileListPane(
                            state = state,
                            selected = selectedSection,
                            onSectionSelected = selectSection,
                            onIntent = onIntent,
                        )
                    } else {
                        ProfileCompact(state = state, onIntent = onIntent, onWhatsNew = onWhatsNew)
                    }
                }
                entry<ProfileDestinations.Section>(
                    metadata = ProfileTwoPaneSceneStrategy.detailPane()
                ) { key ->
                    val section = ProfileSection.entries.firstOrNull { it.name == key.name } ?: DEFAULT_SECTION
                    ProfileSectionPane(section, state, onIntent, onWhatsNew)
                }
                entry<ProfileDestinations.Sub>(
                    metadata = ProfileTwoPaneSceneStrategy.detailPane()
                ) { key ->
                    ProfileRow.entries.firstOrNull { it.name == key.row }?.let { row ->
                        if (twoPane) {
                            ProfileSubPane(
                                row = row,
                                section = selectedSection.takeIf { row != ProfileRow.EditProfile },
                                state = state,
                                onBack = closeSub,
                                onInvite = openInvite,
                                onOpenWeb = openWeb,
                                onSwitchServer = { switchOpen = true },
                            )
                        } else {
                            ProfileSubScreen(
                                row = row,
                                page = key.page,
                                onBack = closeSub,
                                onInvite = openInvite,
                                onOpenWeb = openWeb,
                                onSwitchServer = { openSub(ProfileRow.SwitchServer) },
                                onOpenPage = { page -> backStack.add(ProfileDestinations.Sub(key.row, page)) },
                            )
                        }
                    }
                }
            },
        )
    }

    if (inviteOpen) {
        InviteModal(asSheet = !twoPane, onDismiss = { inviteOpen = false })
    }

    if (switchOpen) {
        SwitchServerRoute(asDialog = true, onClose = { switchOpen = false })
    }

    state.signOut?.let { signOut ->
        SignOutDialog(
            signOut = signOut,
            onConfirm = { onIntent(ProfileIntent.OnSignOutConfirmed) },
            onDismiss = { onIntent(ProfileIntent.OnSignOutDismissed) },
            onEditProfile = if (twoPane) ({ onIntent(ProfileIntent.OnEditProfileClicked) }) else null,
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
    onInvite: () -> Unit = {},
    onOpenWeb: (String) -> Unit = {},
    onSwitchServer: () -> Unit = {},
) {
    val prompt = page?.let(::promptOfPage)
    when (row) {
        ProfileRow.ServerStatus if page == SERVER_STORAGE_PAGE -> {
            ServerStorageRoute(onBack = onBack, onOpenBackups = { onOpenPage(SERVER_BACKUPS_PAGE) }, modifier = modifier)
        }
        ProfileRow.ServerStatus if page == SERVER_BACKUPS_PAGE -> {
            ServerBackupsRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.ServerStatus -> {
            ServerDetailsRoute(onBack = onBack, onSwitchServer = onSwitchServer, onOpenPage = onOpenPage, modifier = modifier)
        }
        ProfileRow.OfflineRecipes if page == OFFLINE_SAVED_PAGE -> {
            SavedRecipesRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Appearance -> {
            AppearanceRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.SwitchServer -> {
            SwitchServerRoute(asDialog = false, onClose = onBack, modifier = modifier)
        }
        ProfileRow.EditProfile -> {
            EditProfileRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.StartScreen -> {
            StartScreenRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Amounts -> {
            AmountsRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Reminders -> {
            RemindersRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.HouseholdSettings -> {
            HouseholdSettingsRoute(onBack = onBack, modifier = modifier)
        }
        ProfileRow.Members -> {
            MembersRoute(onBack = onBack, onInvite = onInvite, onOpenWeb = onOpenWeb, modifier = modifier)
        }
        ProfileRow.GroupSettings if page == PROMPTS_PAGE -> {
            AiPromptsRoute(onBack = onBack, onOpenPrompt = { onOpenPage(promptPage(it)) }, modifier = modifier)
        }
        ProfileRow.GroupSettings if prompt != null -> {
            AiPromptEditRoute(name = prompt, onClose = onBack, modifier = modifier)
        }
        ProfileRow.GroupSettings -> {
            GroupSettingsRoute(onBack = onBack, onOpenPrompts = { onOpenPage(PROMPTS_PAGE) }, modifier = modifier)
        }
        ProfileRow.SendFeedback -> {
            SendFeedbackRoute(onClose = onBack, modifier = modifier)
        }
        ProfileRow.Licenses if page?.startsWith(LICENSE_PAGE_PREFIX) == true -> {
            LicenseDetailRoute(id = page.removePrefix(LICENSE_PAGE_PREFIX), onBack = onBack, modifier = modifier)
        }
        ProfileRow.Licenses -> {
            LicensesRoute(onBack = onBack, onOpenProject = { onOpenPage(licensePage(it)) }, modifier = modifier)
        }
        ProfileRow.OfflineRecipes -> {
            OfflineRecipesRoute(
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
