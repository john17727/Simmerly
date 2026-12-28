package dev.juanrincon.opensimmer.recipes.presentation.share

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.rememberShareText
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareIntent
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareState
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareViewModel
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareStep
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareTab
import dev.juanrincon.opensimmer.recipes.share.presentation.plainTitle
import dev.juanrincon.opensimmer.recipes.share.presentation.shareText
import dev.juanrincon.opensimmer.theme.LocalAmountFormat
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.share_close
import opensimmer.shared.generated.resources.share_copy_link
import opensimmer.shared.generated.resources.share_copy_text
import opensimmer.shared.generated.resources.share_create_another
import opensimmer.shared.generated.resources.share_date_cancel
import opensimmer.shared.generated.resources.share_date_ok
import opensimmer.shared.generated.resources.share_date_title
import opensimmer.shared.generated.resources.share_keep_link
import opensimmer.shared.generated.resources.share_share_link
import opensimmer.shared.generated.resources.share_share_text
import opensimmer.shared.generated.resources.share_title
import opensimmer.shared.generated.resources.share_turn_off_body
import opensimmer.shared.generated.resources.share_turn_off_confirm
import opensimmer.shared.generated.resources.share_turn_off_failed
import opensimmer.shared.generated.resources.share_turn_off_title
import opensimmer.shared.generated.resources.share_turning_off

/**
 * Share recipe, as a link or as text: a bottom sheet on phones and a dialog on wider windows.
 * [recipe] is passed in, so the text has the servings set on its page.
 */
@Composable
fun RecipeShareModal(recipe: RecipeDetailUi, onDismiss: () -> Unit) {
    val viewModel: RecipeShareViewModel = koinViewModel(key = "recipe-share-${recipe.id}") { parametersOf(recipe.id) }
    val state by viewModel.stateFlow.collectAsState()
    // Once per opening, so folding or rotating keeps the tab, the choices and a link just made.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(RecipeShareIntent.Opened)
        }
    }
    val close = {
        viewModel.onEvent(RecipeShareIntent.Closed)
        onDismiss()
    }
    val message = recipe.shareText(state.parts, LocalAmountFormat.current).asString()
    if (isMediumWidthOrWider()) {
        ShareDialog(state, recipe, message, viewModel::onEvent, close)
    } else {
        ShareSheet(state, recipe, message, viewModel::onEvent, close)
    }
    if (state.turningOffId != null) TurnOffDialog(state, viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareSheet(
    state: RecipeShareState,
    recipe: RecipeDetailUi,
    message: String,
    onEvent: (RecipeShareIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        ShareSheetContent(state, recipe, message, onEvent, onDismiss, Modifier.navigationBarsPadding())
    }
}

@Composable
internal fun ShareSheetContent(
    state: RecipeShareState,
    recipe: RecipeDetailUi,
    message: String,
    onEvent: (RecipeShareIntent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val share = rememberShareText(stringResource(Res.string.share_title))
    Column(modifier) {
        ShareHeader(
            recipe.plainTitle, onDismiss, wide = false,
            modifier = Modifier.padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            ShareTabs(state.tab, { onEvent(RecipeShareIntent.TabSelected(it)) }, Modifier.fillMaxWidth(), height = 44.dp)
            BannerLine(state.banner)
            val current = state.current
            when {
                state.tab == ShareTab.Text -> {
                    SendsAsMessage(isDesktop = false)
                    PartChips(state.parts, recipe, onEvent)
                    MessagePreview(message, Modifier.fillMaxWidth().height(296.dp))
                    ServingsNote(recipe)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CopyOutlinedButton(message, Modifier.weight(2f))
                        MainButton(stringResource(Res.string.share_share_text), Icons.Rounded.Share, Modifier.weight(3f).heightIn(min = 48.dp)) {
                            share?.invoke(message)
                        }
                    }
                }

                state.step == ShareStep.Loading -> Loading(Modifier.fillMaxWidth().height(240.dp))

                state.step == ShareStep.Ready && current != null -> {
                    QrCard(current.url, codeSize = 168.dp, modifier = Modifier.fillMaxWidth())
                    LinkRow(current, showCopy = true)
                    MainButton(stringResource(Res.string.share_share_link), Icons.Rounded.Share, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        share?.invoke(current.url)
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        MoreButton(state, onEvent)
                        TurnOffButton { onEvent(RecipeShareIntent.TurnOffRequested(current.id)) }
                    }
                }

                state.step == ShareStep.List -> {
                    LinkList(state, onEvent, isDesktop = false)
                    OutlinedIconButton(
                        stringResource(Res.string.share_create_another), Icons.Rounded.AddLink, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { onEvent(RecipeShareIntent.NewLinkClicked) }
                }

                else -> {
                    NewLinkForm(state, onEvent, onPickDate = { pickingDate = true }, wide = false)
                    CreateButton(state, onEvent, Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
            }
        }
    }
    if (pickingDate) {
        LastDayDialog(
            selected = state.lastDay,
            today = state.today,
            onPick = {
                pickingDate = false
                onEvent(RecipeShareIntent.DatePicked(it))
            },
            onDismiss = { pickingDate = false },
        )
    }
}

@Composable
private fun ShareDialog(
    state: RecipeShareState,
    recipe: RecipeDetailUi,
    message: String,
    onEvent: (RecipeShareIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(24.dp).widthIn(max = 640.dp).fillMaxWidth(),
        ) {
            ShareDialogContent(state, recipe, message, onEvent, onDismiss)
        }
    }
}

@Composable
internal fun ShareDialogContent(
    state: RecipeShareState,
    recipe: RecipeDetailUi,
    message: String,
    onEvent: (RecipeShareIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    // Desktop can't open a share sheet, so its main button copies.
    val share = rememberShareText(stringResource(Res.string.share_title))
    val isDesktop = share == null
    val copyMain = rememberCopier()
    val current = state.current
    val isText = state.tab == ShareTab.Text
    // What Enter does: the same as the main button at the bottom right.
    val main: (() -> Unit)? = when {
        isText -> ({ if (share != null) share(message) else copyMain.copy(message) })
        state.step == ShareStep.New && !state.isOffline -> ({ onEvent(RecipeShareIntent.CreateLink) })
        state.step == ShareStep.Ready && current != null ->
            ({ if (share != null) share(current.url) else copyMain.copy(current.url) })
        else -> null
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .focusRequester(focus)
            // Not the preview pass: a button that has the focus keeps its own Enter.
            .onKeyEvent { event ->
                if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) main?.invoke()
                main != null
            }
            .focusable()
            .padding(24.dp),
    ) {
        ShareHeader(recipe.plainTitle, onDismiss, wide = true)
        ShareTabs(
            state.tab, { onEvent(RecipeShareIntent.TabSelected(it)) }, Modifier.width(320.dp),
            height = if (isDesktop) 40.dp else 44.dp,
        )
        // One height for every step, so nothing jumps. It gives way where the window is short.
        Box(Modifier.weight(1f, fill = false).height(308.dp).fillMaxWidth()) {
            when {
                isText -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SendsAsMessage(isDesktop)
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.weight(1f)) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.width(176.dp).verticalScroll(rememberScrollState()),
                        ) {
                            PartCheckboxes(state.parts, recipe, onEvent, rowHeight = if (isDesktop) 40.dp else 44.dp)
                            ServingsNote(recipe)
                        }
                        MessagePreview(message, Modifier.weight(1f).heightIn(max = 308.dp))
                    }
                }

                state.step == ShareStep.Loading -> Loading(Modifier.fillMaxWidth().height(308.dp))

                else -> Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    BannerLine(state.banner)
                    when (state.step) {
                        ShareStep.Ready if current != null -> ReadyWide(current, recipe, isDesktop)
                        ShareStep.List -> LinkList(state, onEvent, isDesktop)
                        else -> NewLinkForm(state, onEvent, onPickDate = {}, wide = true, isDesktop = isDesktop)
                    }
                }
            }
        }
        val buttonHeight = Modifier.heightIn(min = if (isDesktop) 40.dp else 48.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isText && state.step == ShareStep.Ready && current != null) {
                    MoreButton(state, onEvent)
                    TurnOffButton { onEvent(RecipeShareIntent.TurnOffRequested(current.id)) }
                }
                if (isText && !isDesktop) CopyOutlinedButton(message, buttonHeight)
            }
            when {
                isText || state.step == ShareStep.Ready -> {
                    if (isDesktop) {
                        val label = stringResource(if (isText) Res.string.share_copy_text else Res.string.share_copy_link)
                        CopyMainButton(copyMain.copied, label, buttonHeight) { main?.invoke() }
                    } else {
                        val label = stringResource(if (isText) Res.string.share_share_text else Res.string.share_share_link)
                        MainButton(label, Icons.Rounded.Share, buttonHeight) { main?.invoke() }
                    }
                }
                state.step == ShareStep.List ->
                    OutlinedIconButton(stringResource(Res.string.share_create_another), Icons.Rounded.AddLink, buttonHeight) {
                        onEvent(RecipeShareIntent.NewLinkClicked)
                    }
                else -> CreateButton(state, onEvent, buttonHeight)
            }
        }
    }
}

@Composable
private fun ShareHeader(title: String, onDismiss: () -> Unit, wide: Boolean, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.share_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = dmSerifDisplayFontFamily(),
                    fontSize = if (wide) 28.sp else 24.sp,
                    lineHeight = if (wide) 36.sp else 32.sp,
                ),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.share_close)) }
    }
}

@Composable
private fun Loading(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun TurnOffDialog(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit) {
    val dismiss = { onEvent(RecipeShareIntent.TurnOffDismissed) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(Res.string.share_turn_off_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.share_turn_off_body))
                if (state.turnOffFailed) ErrorLine(stringResource(Res.string.share_turn_off_failed))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(RecipeShareIntent.TurnOffConfirmed) },
                enabled = !state.isTurningOff,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(if (state.isTurningOff) Res.string.share_turning_off else Res.string.share_turn_off_confirm)) }
        },
        dismissButton = { TextButton(onClick = dismiss, enabled = !state.isTurningOff) { Text(stringResource(Res.string.share_keep_link)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LastDayDialog(selected: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // Material's picker counts days in UTC.
    val firstMillis = today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = selected.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        yearRange = today.year..today.year + 10,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= firstMillis
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = picker.selectedDateMillis != null,
                onClick = {
                    picker.selectedDateMillis?.let {
                        onPick(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date)
                    }
                },
            ) { Text(stringResource(Res.string.share_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.share_date_cancel)) } },
    ) {
        DatePicker(
            state = picker,
            title = { Text(stringResource(Res.string.share_date_title), modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) },
            showModeToggle = false,
        )
    }
}
