package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.about.domain.FeedbackDetails
import dev.juanrincon.opensimmer.about.domain.FeedbackKind
import dev.juanrincon.opensimmer.about.domain.feedbackCopyText
import dev.juanrincon.opensimmer.about.domain.feedbackThemeLine
import dev.juanrincon.opensimmer.about.domain.format
import dev.juanrincon.opensimmer.about.domain.githubIssueUrl
import dev.juanrincon.opensimmer.about.presentation.FeedbackIntent
import dev.juanrincon.opensimmer.about.presentation.FeedbackNotice
import dev.juanrincon.opensimmer.about.presentation.FeedbackState
import dev.juanrincon.opensimmer.about.presentation.FeedbackViewModel
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.plainTextClipEntry
import dev.juanrincon.opensimmer.core.presentation.rememberAppVersion
import dev.juanrincon.opensimmer.core.presentation.rememberPlatformDetails
import dev.juanrincon.opensimmer.profile.presentation.components.ConnectedChoice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.*
import opensimmer.shared.generated.resources.Res

/** Send feedback as a full-window phone screen, closed with ×; the buttons stay pinned at the bottom. */
@Composable
fun SendFeedbackRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedbackViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val actions = rememberFeedbackActions(state, viewModel::onEvent)
    FeedbackNotices(state.notice, snackbar, viewModel::onEvent)
    SendFeedbackScreen(
        state = state,
        details = actions.details,
        onEvent = viewModel::onEvent,
        onCopy = actions.copy,
        onSend = actions.send,
        onClose = onClose,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state. */
@Composable
internal fun SendFeedbackScreen(
    state: FeedbackState,
    details: FeedbackDetails,
    onEvent: (FeedbackIntent) -> Unit,
    onCopy: () -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_send_feedback),
        onBack = onClose,
        closes = true,
        backLabel = stringResource(Res.string.feedback_close),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FeedbackButtons(
                        enabled = state.canSend,
                        onCopy = onCopy,
                        onSend = onSend,
                        pane = false,
                        modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        FeedbackBody(
            state = state,
            details = details,
            onEvent = onEvent,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        )
    }
}

/** Send feedback inside the two-pane layout's detail pane, under its header; buttons end the content. */
@Composable
fun SendFeedbackPaneRoute(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: FeedbackViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val actions = rememberFeedbackActions(state, viewModel::onEvent)
    FeedbackNotices(state.notice, snackbar, viewModel::onEvent)
    SendFeedbackPane(state, actions.details, viewModel::onEvent, actions.copy, actions.send, modifier)
}

/** The detail pane's content drawn from state. */
@Composable
internal fun SendFeedbackPane(
    state: FeedbackState,
    details: FeedbackDetails,
    onEvent: (FeedbackIntent) -> Unit,
    onCopy: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth().padding(bottom = 32.dp)) {
        FeedbackBody(state = state, details = details, onEvent = onEvent, pane = true)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FeedbackButtons(enabled = state.canSend, onCopy = onCopy, onSend = onSend, pane = true)
    }
}

private class FeedbackActions(
    val details: FeedbackDetails,
    val copy: () -> Unit,
    val send: () -> Unit,
)

@Composable
private fun rememberFeedbackActions(state: FeedbackState, onEvent: (FeedbackIntent) -> Unit): FeedbackActions {
    val platform = rememberPlatformDetails()
    val appVersion = rememberAppVersion()
    val details = FeedbackDetails(
        appVersion = appVersion,
        appBuild = platform.appBuild,
        os = platform.os,
        device = platform.device,
        mealieVersion = state.mealieVersion,
        language = platform.language,
        theme = feedbackThemeLine(state.settings, dynamicColorOffered = true),
    )
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val included = details.takeIf { state.includeDetails }
    return FeedbackActions(
        details = details,
        copy = {
            if (state.canSend) {
                scope.launch {
                    clipboard.setClipEntry(plainTextClipEntry(feedbackCopyText(state.kind, state.text, included)))
                    onEvent(FeedbackIntent.Copied)
                }
            }
        },
        send = {
            if (state.canSend) {
                runCatching { uriHandler.openUri(githubIssueUrl(state.kind, state.text, included)) }
                    .onSuccess { onEvent(FeedbackIntent.Sent) }
            }
        },
    )
}

@Composable
private fun FeedbackNotices(notice: FeedbackNotice?, snackbar: SnackbarHostState, onEvent: (FeedbackIntent) -> Unit) {
    LaunchedEffect(notice) {
        val [message, action] = when (notice) {
            FeedbackNotice.Opened -> Res.string.feedback_sent to Res.string.feedback_sent_clear
            FeedbackNotice.Copied -> Res.string.feedback_copied to Res.string.feedback_copied_ok
            null -> return@LaunchedEffect
        }
        val result = snackbar.showSnackbar(getString(message), getString(action), duration = SnackbarDuration.Long)
        onEvent(if (result == SnackbarResult.ActionPerformed) FeedbackIntent.NoticeAction else FeedbackIntent.NoticeDismissed)
    }
}

private data class KindCopy(
    val label: StringResource,
    val icon: ImageVector,
    val fieldLabel: StringResource,
    val placeholder: StringResource,
    val help: StringResource,
)

private fun FeedbackKind.copy(): KindCopy = when (this) {
    FeedbackKind.Problem -> KindCopy(
        Res.string.feedback_kind_problem, Icons.Rounded.BugReport, Res.string.feedback_label_problem,
        Res.string.feedback_placeholder_problem, Res.string.feedback_help_problem,
    )
    FeedbackKind.Idea -> KindCopy(
        Res.string.feedback_kind_idea, Icons.Rounded.Lightbulb, Res.string.feedback_label_idea,
        Res.string.feedback_placeholder_idea, Res.string.feedback_help_idea,
    )
    FeedbackKind.Other -> KindCopy(
        Res.string.feedback_kind_other, Icons.Rounded.ChatBubble, Res.string.feedback_label_other,
        Res.string.feedback_placeholder_other, Res.string.feedback_help_other,
    )
}

@Composable
internal fun FeedbackBody(
    state: FeedbackState,
    details: FeedbackDetails,
    onEvent: (FeedbackIntent) -> Unit,
    modifier: Modifier = Modifier,
    pane: Boolean = false,
    desktop: Boolean = rememberPlatformDetails().desktop,
) {
    val kind = state.kind.copy()
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.feedback_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.feedback_kind_heading),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            ConnectedChoice(
                options = FeedbackKind.entries,
                selected = state.kind,
                onSelect = { onEvent(FeedbackIntent.KindSelected(it)) },
                modifier = if (pane) Modifier.widthIn(max = 480.dp) else Modifier,
            ) { option ->
                val copy = option.copy()
                Icon(
                    if (option == state.kind) Icons.Rounded.Check else copy.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(stringResource(copy.label), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
            }
        }

        SyncedOutlinedTextField(
            value = state.text,
            onValueChange = { onEvent(FeedbackIntent.TextChanged(it)) },
            label = { Text(stringResource(kind.fieldLabel)) },
            placeholder = { Text(stringResource(kind.placeholder)) },
            supportingText = { Text(stringResource(kind.help)) },
            modifier = Modifier.fillMaxWidth().height(176.dp + 24.dp),
        )

        SettingsCard {
            SwitchRow(
                icon = if (desktop) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
                title = stringResource(Res.string.feedback_details),
                subtitle = stringResource(Res.string.feedback_details_sub),
                checked = state.includeDetails,
                onCheckedChange = { onEvent(FeedbackIntent.DetailsToggled(it)) },
            )
            AnimatedVisibility(state.includeDetails) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onEvent(FeedbackIntent.PreviewToggled) }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(start = 56.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        Text(
                            stringResource(Res.string.feedback_details_preview),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (state.previewOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    AnimatedVisibility(state.previewOpen) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 56.dp, end = 16.dp, bottom = 16.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    details.format(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            Text(
                                stringResource(Res.string.feedback_details_never),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Copy and Open GitHub issue, with the note about GitHub accounts. Panes right-align them. */
@Composable
private fun FeedbackButtons(
    enabled: Boolean,
    onCopy: () -> Unit,
    onSend: () -> Unit,
    pane: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (pane) Alignment.End else Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (pane) Alignment.End else Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onCopy,
                enabled = enabled,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp))
                Text(stringResource(Res.string.feedback_copy), modifier = Modifier.padding(start = 8.dp))
            }
            Button(
                onClick = onSend,
                enabled = enabled,
                modifier = Modifier.height(48.dp).then(if (pane) Modifier else Modifier.weight(1f)),
            ) {
                Text(stringResource(Res.string.feedback_send))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 8.dp).size(20.dp))
            }
        }
        Text(
            stringResource(Res.string.feedback_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (pane) TextAlign.End else TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun SendFeedbackPreview() = OpenSimmerTheme(darkTheme = false) {
    SendFeedbackScreen(
        state = FeedbackState(text = "The timer stops when I leave the recipe."),
        details = FeedbackDetails("1.0", "1", "Android 16", "Pixel 9", "3.32.0", "English (United States)", "System"),
        onEvent = {},
        onCopy = {},
        onSend = {},
        onClose = {},
        snackbar = remember { SnackbarHostState() },
    )
}
