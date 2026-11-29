package dev.juanrincon.simmerly.profile.presentation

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
import dev.juanrincon.simmerly.core.presentation.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.rememberAppVersion
import dev.juanrincon.simmerly.core.presentation.supportsHaptics
import dev.juanrincon.simmerly.profile.presentation.components.SectionHeader
import dev.juanrincon.simmerly.profile.presentation.components.SectionListItem
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenHeader
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSection
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.profile_section_about_sub
import simmerly.shared.generated.resources.profile

/**
 * The foldable and desktop layout: account and section list on the left, the selected section's
 * rows (or an open sub-screen) on the right.
 */
@Composable
fun ProfileTwoPane(
    state: ProfileState,
    selectedSection: ProfileSection,
    onSectionSelected: (ProfileSection) -> Unit,
    subRow: ProfileRow?,
    onCloseSub: () -> Unit,
    onIntent: (ProfileIntent) -> Unit,
    onWhatsNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appVersion = rememberAppVersion()
    val sections = state.sections
    val selected = sections.firstOrNull { it.section == selectedSection } ?: sections.firstOrNull()

    Scaffold(modifier = modifier.fillMaxSize(), containerColor = MaterialTheme.colorScheme.background) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            // The designs draw the list at 424dp (foldable) and 440dp (desktop) in 1100-1440dp windows;
            // in a narrower window it shrinks so the detail pane keeps enough room.
            val maxListWidth = if (maxWidth >= 1000.dp) 440.dp else 424.dp
            val listWidth = (maxWidth * 0.42f).coerceIn(340.dp, maxListWidth)
            val detailPadding = if (maxWidth >= 1000.dp) 48.dp else 24.dp
            Row(Modifier.fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .width(listWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                ) {
                    Text(
                        text = state.account?.name ?: stringResource(Res.string.profile),
                        style = MaterialTheme.typography.displaySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ProfileTop(state, onIntent, nameInTitle = true)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sections.forEach { entry ->
                            SectionListItem(
                                section = entry.section,
                                state = state,
                                selected = entry.section == selected?.section,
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
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        when {
                            subRow != null -> SubPane(subRow, selected?.section, state, onCloseSub)
                            selected != null -> {
                                SectionHeader(selected.section, selected.section.subtitle(state, appVersion))
                                SectionBody(selected.section, selected.rows, state, onIntent, onWhatsNew)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubPane(row: ProfileRow, section: ProfileSection?, state: ProfileState, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val breadcrumb = if (row == ProfileRow.EditProfile || row == ProfileRow.Invite || section == null) {
        stringResource(Res.string.profile)
    } else {
        section.title()
    }
    SubScreenHeader(breadcrumb = breadcrumb, title = row.title(state), onBack = onBack)
    if (row == ProfileRow.Appearance) {
        AppearanceContent()
    } else {
        ComingSoon(row, Modifier.fillMaxWidth().heightIn(min = 360.dp))
    }
}

