package dev.juanrincon.opensimmer.recipes.presentation.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.DuplicateState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.duplicate_title
import opensimmer.shared.generated.resources.duplicate_name
import opensimmer.shared.generated.resources.duplicate_name_missing
import opensimmer.shared.generated.resources.duplicate_name_help
import opensimmer.shared.generated.resources.duplicate_explanation
import opensimmer.shared.generated.resources.duplicate_failed
import opensimmer.shared.generated.resources.duplicate_cancel
import opensimmer.shared.generated.resources.duplicate_confirm
import opensimmer.shared.generated.resources.duplicate_retry
import opensimmer.shared.generated.resources.duplicate_submitting

/** Names the copy before it's made. The same dialog on every device, wider where there's room. */
@Composable
internal fun DuplicateRecipeDialog(state: DuplicateState, onEvent: (RecipeDetailsIntent) -> Unit) {
    val onDismiss = { onEvent(RecipeDetailsIntent.DismissDuplicate) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
        ) {
            DuplicateRecipeContent(state, onEvent, onDismiss, wide = isMediumWidthOrWider())
        }
    }
}

@Composable
internal fun DuplicateRecipeContent(
    state: DuplicateState,
    onEvent: (RecipeDetailsIntent) -> Unit,
    onDismiss: () -> Unit,
    wide: Boolean,
) {
    val canConfirm = !state.isNameMissing && !state.isSubmitting
    // Starts with everything selected, so typing replaces the suggested name.
    var field by remember { mutableStateOf(TextFieldValue(state.name, TextRange(0, state.name.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        verticalArrangement = Arrangement.spacedBy(if (wide) 20.dp else 16.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        Text(
            stringResource(Res.string.duplicate_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = dmSerifDisplayFontFamily(),
                fontSize = if (wide) 28.sp else 24.sp,
                lineHeight = if (wide) 36.sp else 32.sp,
            ),
            modifier = Modifier.semantics { heading() },
        )
        OutlinedTextField(
            value = field,
            onValueChange = { new ->
                field = new.copy(text = new.text.replace('\n', ' '))
                onEvent(RecipeDetailsIntent.DuplicateNameChanged(field.text))
            },
            label = { Text(stringResource(Res.string.duplicate_name)) },
            supportingText = {
                Text(stringResource(if (state.isNameMissing) Res.string.duplicate_name_missing else Res.string.duplicate_name_help))
            },
            isError = state.isNameMissing,
            enabled = !state.isSubmitting,
            singleLine = wide,
            maxLines = if (wide) 1 else 3,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (canConfirm) onEvent(RecipeDetailsIntent.ConfirmDuplicate) },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                // A hardware Enter duplicates, even where the field wraps onto a second line.
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown && canConfirm) onEvent(RecipeDetailsIntent.ConfirmDuplicate)
                    true
                },
        )
        Text(
            stringResource(Res.string.duplicate_explanation),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.failed) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(Res.string.duplicate_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onDismiss, enabled = !state.isSubmitting) { Text(stringResource(Res.string.duplicate_cancel)) }
            Button(onClick = { onEvent(RecipeDetailsIntent.ConfirmDuplicate) }, enabled = canConfirm) {
                Text(
                    stringResource(
                        when {
                            state.isSubmitting -> Res.string.duplicate_submitting
                            state.failed -> Res.string.duplicate_retry
                            else -> Res.string.duplicate_confirm
                        }
                    )
                )
            }
        }
    }
}
