package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.delete
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.profile.domain.AiPrompt
import dev.juanrincon.opensimmer.profile.domain.AiPrompts
import dev.juanrincon.opensimmer.profile.domain.GLOBAL_PROMPT
import dev.juanrincon.opensimmer.profile.domain.PROMPT_MAX_LENGTH
import dev.juanrincon.opensimmer.profile.domain.PromptMode
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptEditIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptEditState
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptsIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptsState
import dev.juanrincon.opensimmer.profile.presentation.orbit.PromptNotice
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import dev.juanrincon.opensimmer.theme.amber
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

private val ChipShape = RoundedCornerShape(6.dp)
private val CodeShape = RoundedCornerShape(8.dp)

// region What each prompt is

/** How a prompt reads in the app; Mealie only gives its name. */
internal data class PromptInfo(
    val icon: ImageVector,
    val title: StringResource?,
    val sub: StringResource?,
    val desc: StringResource?,
)

/** In the order the design lists them; prompts this app doesn't know yet follow. */
private val Prompts: Map<String, PromptInfo> = linkedMapOf(
    "recipes.build-recipe" to PromptInfo(
        Icons.AutoMirrored.Rounded.ReceiptLong, Res.string.ai_prompt_build_title,
        Res.string.ai_prompt_build_sub, Res.string.ai_prompt_build_desc,
    ),
    "recipes.enrich-instructions" to PromptInfo(
        Icons.Rounded.FormatListNumbered, Res.string.ai_prompt_enrich_title,
        Res.string.ai_prompt_enrich_sub, Res.string.ai_prompt_enrich_desc,
    ),
    "recipes.parse-recipe-ingredients" to PromptInfo(
        Icons.Rounded.EggAlt, Res.string.ai_prompt_ingredients_title,
        Res.string.ai_prompt_ingredients_sub, Res.string.ai_prompt_ingredients_desc,
    ),
    "recipes.parse-recipe-video" to PromptInfo(
        Icons.Rounded.Videocam, Res.string.ai_prompt_video_title,
        Res.string.ai_prompt_video_sub, Res.string.ai_prompt_video_desc,
    ),
    "recipes.resolve-organizers" to PromptInfo(
        Icons.Rounded.Sell, Res.string.ai_prompt_organizers_title,
        Res.string.ai_prompt_organizers_sub, Res.string.ai_prompt_organizers_desc,
    ),
    "recipes.translate-recipe" to PromptInfo(
        Icons.Rounded.Translate, Res.string.ai_prompt_translate_title,
        Res.string.ai_prompt_translate_sub, Res.string.ai_prompt_translate_desc,
    ),
    "system.compile-source" to PromptInfo(
        Icons.Rounded.Description, Res.string.ai_prompt_compile_title,
        Res.string.ai_prompt_compile_sub, Res.string.ai_prompt_compile_desc,
    ),
    "system.transcribe-audio" to PromptInfo(
        Icons.Rounded.GraphicEq, Res.string.ai_prompt_transcribe_title,
        Res.string.ai_prompt_transcribe_sub, Res.string.ai_prompt_transcribe_desc,
    ),
    GLOBAL_PROMPT to PromptInfo(
        Icons.AutoMirrored.Rounded.PlaylistAdd, Res.string.ai_prompt_global_title,
        null, Res.string.ai_prompt_global_desc,
    ),
)

private val UnknownPrompt = PromptInfo(Icons.Rounded.AutoAwesome, null, null, null)

internal fun promptInfo(name: String): PromptInfo = Prompts[name] ?: UnknownPrompt

/** "recipes.suggest-sides" → "Suggest sides", for prompts newer than this app. */
@Composable
internal fun promptTitle(name: String): String = promptInfo(name).title?.let { stringResource(it) }
    ?: name.substringAfterLast('.').replace('-', ' ').replaceFirstChar { it.uppercase() }

private fun List<AiPrompt>.inDesignOrder(): List<AiPrompt> {
    val order = Prompts.keys.toList()
    return sortedBy { prompt -> order.indexOf(prompt.name).takeIf { it >= 0 } ?: Int.MAX_VALUE }
}

// endregion

// region List

/** The list of AI prompts as its own phone screen. */
@Composable
fun AiPromptsRoute(
    onBack: () -> Unit,
    onOpenPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiPromptsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendPromptsOpened(viewModel)
    AiPromptsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenPrompt = onOpenPrompt,
        modifier = modifier,
    )
}

/** The list as a phone screen drawn from state. */
@Composable
internal fun AiPromptsScreen(
    state: AiPromptsState,
    onEvent: (AiPromptsIntent) -> Unit,
    onBack: () -> Unit,
    onOpenPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.group_prompts),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        AiPromptsBody(
            state = state,
            onEvent = onEvent,
            onOpenPrompt = onOpenPrompt,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 32.dp),
        )
    }
}

/** The list in the detail pane, under the caller's header; the caller scrolls. */
@Composable
fun AiPromptsPaneRoute(
    onOpenPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiPromptsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendPromptsOpened(viewModel)
    AiPromptsBody(state, viewModel::onEvent, onOpenPrompt, modifier.fillMaxWidth())
}

@Composable
private fun SendPromptsOpened(viewModel: AiPromptsViewModel) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(AiPromptsIntent.Opened)
        }
    }
}

@Composable
internal fun AiPromptsBody(
    state: AiPromptsState,
    onEvent: (AiPromptsIntent) -> Unit,
    onOpenPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = modifier) {
        Text(
            stringResource(Res.string.ai_prompts_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        val prompts = state.prompts
        if (prompts == null) {
            if (state.failed) {
                SettingsNotice(
                    icon = Icons.Rounded.CloudOff,
                    title = stringResource(Res.string.ai_prompts_failed_title),
                    body = stringResource(Res.string.ai_prompts_failed_body),
                    action = stringResource(Res.string.household_retry) to { onEvent(AiPromptsIntent.RetryClicked) },
                )
            } else {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@Column
        }

        SettingsSection(heading = stringResource(Res.string.ai_prompts_section_all)) {
            SettingsCard {
                PromptRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    title = stringResource(Res.string.ai_prompt_global_title),
                    sub = prompts.globalInstructions
                        ?.let { stringResource(Res.string.ai_prompts_global_quoted, it.lineSequence().first().trim()) }
                        ?: stringResource(Res.string.ai_prompts_global_none),
                    onClick = { onOpenPrompt(GLOBAL_PROMPT) },
                    singleLineSub = true,
                )
            }
        }

        val recipe = state.recipePrompts.inDesignOrder()
        if (recipe.isNotEmpty()) {
            SettingsSection(heading = stringResource(Res.string.ai_prompts_section_recipe)) {
                PromptCard(recipe, onOpenPrompt)
            }
        }

        val system = state.systemPrompts.inDesignOrder()
        if (system.isNotEmpty()) {
            SettingsSection(heading = stringResource(Res.string.ai_prompts_section_system)) {
                Text(
                    stringResource(Res.string.ai_prompts_system_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                PromptCard(system, onOpenPrompt)
            }
        }

        if (state.groupName.isNotBlank()) {
            Text(
                stringResource(Res.string.ai_prompts_footer, state.groupName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun PromptCard(prompts: List<AiPrompt>, onOpenPrompt: (String) -> Unit) {
    SettingsCard {
        prompts.forEachIndexed { index, prompt ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val info = promptInfo(prompt.name)
            PromptRow(
                icon = info.icon,
                title = promptTitle(prompt.name),
                sub = info.sub?.let { stringResource(it) } ?: prompt.name,
                chip = { PromptChip(prompt) },
                onClick = { onOpenPrompt(prompt.name) },
            )
        }
    }
}

@Composable
private fun PromptRow(
    icon: ImageVector,
    title: String,
    sub: String,
    onClick: () -> Unit,
    chip: @Composable () -> Unit = {},
    /** The quoted instructions stay on one line; descriptions wrap. */
    singleLineSub: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 72.dp)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                chip()
            }
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (singleLineSub) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

/** Added to (green), Replaced (accent), or amber once Mealie's own prompt moved on under a replacement. */
@Composable
private fun PromptChip(prompt: AiPrompt) {
    val scheme = MaterialTheme.colorScheme
    val [label, icon, colors] = when (prompt.mode) {
        PromptMode.Override if prompt.defaultChanged ->
            Triple(Res.string.ai_prompts_chip_changed, Icons.Rounded.Warning, amber())
        PromptMode.Override ->
            Triple(Res.string.ai_prompts_chip_override, Icons.Rounded.SwapHoriz, scheme.primaryContainer to scheme.onPrimaryContainer)
        PromptMode.Append ->
            Triple(Res.string.ai_prompts_chip_append, Icons.Rounded.Add, scheme.tertiaryContainer to scheme.onTertiaryContainer)
        null -> return
    }
    Chip(stringResource(label), colors.first, colors.second, icon)
}

@Composable
private fun Chip(label: String, container: Color, content: Color, icon: ImageVector? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(ChipShape)
            .background(container)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = content)
        Text(label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
    }
}

// endregion

// region Editor

/** One prompt as its own phone screen. Closing without Save discards the edits. */
@Composable
fun AiPromptEditRoute(
    name: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiPromptEditViewModel = koinViewModel(key = "prompt:$name"),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    SendPromptOpened(name, viewModel)
    PromptNotices(state, viewModel::onEvent, snackbar)
    AiPromptEditScreen(
        name = name,
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** One prompt as a phone screen drawn from state. [name] titles it before the prompt has loaded. */
@Composable
internal fun AiPromptEditScreen(
    name: String,
    state: AiPromptEditState,
    onEvent: (AiPromptEditIntent) -> Unit,
    onClose: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = promptTitle(name),
        onBack = onClose,
        closes = true,
        backLabel = stringResource(Res.string.ai_prompt_close),
        actions = { SaveButton(state, onEvent, Modifier.padding(end = 12.dp)) },
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        AiPromptEditBody(
            state = state,
            onEvent = onEvent,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
}

/**
 * One prompt in the detail pane, with its own header: a close icon, "AI prompts" above its title,
 * and Save. The caller scrolls and places [snackbar]'s host.
 */
@Composable
fun AiPromptEditPaneRoute(
    name: String,
    onClose: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: AiPromptEditViewModel = koinViewModel(key = "prompt:$name"),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendPromptOpened(name, viewModel)
    PromptNotices(state, viewModel::onEvent, snackbar)
    AiPromptEditPane(name, state, viewModel::onEvent, onClose, modifier)
}

/** One prompt in the detail pane drawn from state, with its header. */
@Composable
internal fun AiPromptEditPane(
    name: String,
    state: AiPromptEditState,
    onEvent: (AiPromptEditIntent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        SubScreenHeader(
            breadcrumb = stringResource(Res.string.group_prompts),
            title = promptTitle(name),
            onBack = onClose,
            closes = true,
            backLabel = stringResource(Res.string.ai_prompt_close),
            actions = { SaveButton(state, onEvent) },
        )
        AiPromptEditBody(state, onEvent)
    }
}

/** Once per opening of [name]: a rotation keeps the edits, reopening starts from what Mealie has. */
@Composable
private fun SendPromptOpened(name: String, viewModel: AiPromptEditViewModel) {
    var opened by rememberSaveable(name) { mutableStateOf(false) }
    LaunchedEffect(name) {
        if (!opened) {
            opened = true
            viewModel.onEvent(AiPromptEditIntent.Opened(name))
        }
    }
}

@Composable
private fun PromptNotices(state: AiPromptEditState, onEvent: (AiPromptEditIntent) -> Unit, snackbar: SnackbarHostState) {
    val notice = state.notice ?: return
    val message = stringResource(
        when (notice) {
            PromptNotice.Saved -> if (state.isGlobal) Res.string.ai_prompt_global_saved else Res.string.ai_prompt_saved
            PromptNotice.Reset -> if (state.isGlobal) Res.string.ai_prompt_global_cleared else Res.string.ai_prompt_reset
            PromptNotice.SaveFailed -> Res.string.ai_prompt_save_failed
        }
    )
    LaunchedEffect(notice) {
        snackbar.showSnackbar(message)
        onEvent(AiPromptEditIntent.NoticeShown)
    }
}

@Composable
private fun SaveButton(state: AiPromptEditState, onEvent: (AiPromptEditIntent) -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = { onEvent(AiPromptEditIntent.SaveClicked) }, enabled = state.canSave, modifier = modifier) {
        if (state.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else Text(stringResource(Res.string.ai_prompt_save))
    }
}

@Composable
internal fun AiPromptEditBody(
    state: AiPromptEditState,
    onEvent: (AiPromptEditIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier) {
        when {
            state.loading -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }
            state.loadFailed -> {
                SettingsNotice(
                    icon = Icons.Rounded.CloudOff,
                    title = stringResource(Res.string.ai_prompt_load_failed),
                    body = stringResource(Res.string.ai_prompts_failed_body),
                    action = stringResource(Res.string.household_retry) to { onEvent(AiPromptEditIntent.RetryClicked) },
                )
                return@Column
            }
        }
        if (state.showChangedBanner) ChangedBanner()
        if (state.isSystem) {
            SettingsNotice(
                icon = Icons.Rounded.Shield,
                title = stringResource(Res.string.ai_prompt_system_title),
                body = stringResource(Res.string.ai_prompt_system_body),
            )
        }
        promptInfo(state.name).desc?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (!state.isGlobal) ModePicker(state, onEvent)
        if (state.showText) PromptText(state, onEvent)
        if (!state.isGlobal) DefaultPrompt(state, onEvent)
        if (state.isGlobal) {
            TextButton(
                onClick = { onEvent(AiPromptEditIntent.ClearClicked) },
                enabled = !state.saving && state.savedText.isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, null, Modifier.size(18.dp))
                Text(stringResource(Res.string.ai_prompt_clear), Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun ChangedBanner() {
    val [container, content] = amber()
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Rounded.Warning, null, Modifier.padding(top = 2.dp).size(20.dp), tint = content)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.ai_prompt_changed_title),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
            Text(stringResource(Res.string.ai_prompt_changed_body), style = MaterialTheme.typography.bodySmall, color = content)
        }
    }
}

private val Modes = listOf(
    null to Res.string.ai_prompt_mode_default,
    PromptMode.Append to Res.string.ai_prompt_mode_append,
    PromptMode.Override to Res.string.ai_prompt_mode_override,
)

@Composable
private fun ModePicker(state: AiPromptEditState, onEvent: (AiPromptEditIntent) -> Unit) {
    val label = stringResource(Res.string.ai_prompt_modes)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = label }) {
            Modes.forEachIndexed { index, [mode, title] ->
                SegmentedButton(
                    selected = state.mode == mode,
                    onClick = { onEvent(AiPromptEditIntent.ModePicked(mode)) },
                    shape = SegmentedButtonDefaults.itemShape(index, Modes.size),
                    enabled = !state.saving,
                ) {
                    Text(stringResource(title), maxLines = 1)
                }
            }
        }
        Text(
            stringResource(
                when (state.mode) {
                    null -> Res.string.ai_prompt_mode_default_help
                    PromptMode.Append -> Res.string.ai_prompt_mode_append_help
                    PromptMode.Override -> Res.string.ai_prompt_mode_override_help
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun PromptText(state: AiPromptEditState, onEvent: (AiPromptEditIntent) -> Unit) {
    val override = !state.isGlobal && state.mode == PromptMode.Override
    SyncedOutlinedTextField(
        value = state.text,
        onValueChange = { onEvent(AiPromptEditIntent.TextChanged(it)) },
        label = {
            Text(
                stringResource(
                    when {
                        state.isGlobal -> Res.string.ai_prompt_text_global
                        override -> Res.string.ai_prompt_text_override
                        else -> Res.string.ai_prompt_text_append
                    }
                )
            )
        },
        placeholder = { Text(stringResource(Res.string.ai_prompt_text_placeholder)) },
        supportingText = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        when {
                            state.isGlobal -> Res.string.ai_prompt_text_help_global
                            override -> Res.string.ai_prompt_text_help_override
                            else -> Res.string.ai_prompt_text_help_append
                        }
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(stringResource(Res.string.ai_prompt_count, state.text.length.grouped(), PROMPT_MAX_LENGTH.grouped()))
            }
        },
        // As the view model does: the rest of a paste that's too long is cut off.
        inputTransformation = { if (length > PROMPT_MAX_LENGTH) delete(PROMPT_MAX_LENGTH, length) },
        enabled = !state.saving,
        minLines = if (override) 9 else 6,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (override) 240.dp else 168.dp),
    )
}

/** 20000 → "20,000". */
private fun Int.grouped(): String = toString().reversed().chunked(3).joinToString(",").reversed()

@Composable
private fun DefaultPrompt(state: AiPromptEditState, onEvent: (AiPromptEditIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { onEvent(AiPromptEditIntent.DefaultToggled) }
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Article, null, tint = scheme.onSurfaceVariant)
            Text(
                stringResource(Res.string.ai_prompt_default),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (state.showChangedBanner) {
                val [container, content] = amber()
                Chip(stringResource(Res.string.ai_prompt_default_updated), container, content)
            }
            Icon(if (state.defaultOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant)
        }
        if (state.defaultOpen) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                Text(
                    state.defaultContent,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CodeShape)
                        .background(scheme.surfaceContainerLowest)
                        .border(1.dp, scheme.outlineVariant, CodeShape)
                        .padding(12.dp),
                )
                Text(
                    stringResource(
                        if (state.showChangedBanner) Res.string.ai_prompt_default_foot_changed else Res.string.ai_prompt_default_foot
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

// endregion

@Preview
@Composable
private fun AiPromptsPreview() = OpenSimmerTheme(darkTheme = false) {
    AiPromptsScreen(
        state = AiPromptsState(
            prompts = AiPrompts("Use metric units.", Prompts.keys.take(3).map { AiPrompt(it, isSystem = false, defaultContent = "") }),
            groupName = "Family",
        ),
        onEvent = {},
        onBack = {},
        onOpenPrompt = {},
    )
}

@Preview
@Composable
private fun AiPromptEditPreview() = OpenSimmerTheme(darkTheme = false) {
    val name = Prompts.keys.first()
    AiPromptEditScreen(
        name = name,
        state = AiPromptEditState(name, loading = false, mode = PromptMode.Append, text = "Keep steps short.", defaultContent = "Read the recipe."),
        onEvent = {},
        onClose = {},
        snackbar = remember { SnackbarHostState() },
    )
}
