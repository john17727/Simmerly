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
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenHeader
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
@Composable
fun ProfileContent(
    modifier: Modifier = Modifier,
    onAtRootChanged: (Boolean) -> Unit = {},
    viewModel: ProfileScreenViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val twoPane = isProfileTwoPane()
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    var sectionName by rememberSaveable { mutableStateOf(ProfileSection.Device.name) }
    val uriHandler = LocalUriHandler.current
    val serverAddress = state.server?.address.orEmpty()

    LaunchedEffect(sub, twoPane) { onAtRootChanged(sub == null || twoPane) }
    LaunchedEffect(viewModel, serverAddress) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                is ProfileSideEffect.OpenRow -> {
                    sub = effect.row.name
                    if (effect.row != ProfileRow.EditProfile && effect.row != ProfileRow.Invite) {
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
                onSectionSelected = { sectionName = it.name; sub = null },
                subRow = subRow,
                onCloseSub = { sub = null },
                onIntent = onIntent,
                onWhatsNew = onWhatsNew,
            )
        } else if (subRow != null) {
            ProfileSubScreen(subRow, onBack = { sub = null })
        } else {
            ProfileCompact(state = state, onIntent = onIntent, onWhatsNew = onWhatsNew)
        }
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
internal fun ProfileSubScreen(row: ProfileRow, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    if (row == ProfileRow.Appearance) {
        AppearanceScreen(onBack = onBack, modifier = modifier)
    } else {
        androidx.compose.foundation.layout.Column(modifier.fillMaxSize()) {
            SubScreenHeader(
                breadcrumb = stringResource(Res.string.profile),
                title = row.title(ProfileState()),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            ComingSoon(row, Modifier.weight(1f).fillMaxWidth().padding(16.dp))
        }
    }
}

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
