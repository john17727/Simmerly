package dev.juanrincon.opensimmer.recipes.presentation.details

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.navigation.PaneWidths
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.recipe_close_settings
import opensimmer.shared.generated.resources.recipe_disable_comments
import opensimmer.shared.generated.resources.recipe_locked
import opensimmer.shared.generated.resources.recipe_public_recipe
import opensimmer.shared.generated.resources.recipe_recipe_settings
import opensimmer.shared.generated.resources.recipe_show_nutrition_values

/**
 * Standard (non-modal) side sheet for foldable and desktop windows: it docks to the right of the
 * recipe and the recipe stays usable beside it, so it sits in a [Row] rather than over a scrim.
 */
@Composable
internal fun StandardSettingsSideSheet(
    visible: Boolean,
    settings: Settings,
    onSettingChanged: (Settings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
        exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .width(PaneWidths.SettingsDocked)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsSheetContent(
                settings = settings,
                onSettingChanged = onSettingChanged,
                onClose = onClose,
                modifier = Modifier.weight(1f).fillMaxHeight().statusBarsPadding()
            )
        }
    }
}

/**
 * Modal side sheet for phones: slides in from the right over a scrim and blocks the recipe until
 * it is dismissed (scrim tap, close button or back).
 */
@Composable
internal fun ModalSettingsSideSheet(
    settings: Settings,
    onSettingChanged: (Settings) -> Unit,
    onDismiss: () -> Unit,
) {
    // The dialog stays up until the slide-out finishes, then reports the dismissal.
    var closing by remember { mutableStateOf(false) }
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = !closing
    LaunchedEffect(closing, visibleState.currentState) {
        if (closing && !visibleState.currentState) onDismiss()
    }
    val requestClose = { closing = true }

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = requestClose
                        )
                )
            }
            AnimatedVisibility(
                visibleState = visibleState,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                    // Swallows taps so they don't fall through to the scrim.
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = PaneWidths.SettingsModalMax)
                        .fillMaxWidth(0.85f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    SettingsSheetContent(
                        settings = settings,
                        onSettingChanged = onSettingChanged,
                        onClose = requestClose,
                        modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSheetContent(
    settings: Settings,
    onSettingChanged: (Settings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 24.dp, end = 8.dp)
        ) {
            Text(
                stringResource(Res.string.recipe_recipe_settings),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.recipe_close_settings))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            SettingRow(stringResource(Res.string.recipe_public_recipe), settings.public) { onSettingChanged(settings.copy(public = it)) }
            SettingRow(stringResource(Res.string.recipe_show_nutrition_values), settings.showNutrition) {
                onSettingChanged(settings.copy(showNutrition = it))
            }
            SettingRow(stringResource(Res.string.recipe_disable_comments), settings.disableComments) {
                onSettingChanged(settings.copy(disableComments = it))
            }
            SettingRow(stringResource(Res.string.recipe_locked), settings.locked) { onSettingChanged(settings.copy(locked = it)) }
        }
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptics = rememberAppHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = {
                haptics.toggle(it)
                onCheckedChange(it)
            })
            .padding(horizontal = 24.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

private val previewSettings = Settings(
    public = true,
    showNutrition = true,
    showAssets = true,
    landscapeView = false,
    disableComments = false,
    locked = false
)

@Preview
@Composable
private fun StandardSettingsSideSheetPreview() {
    OpenSimmerTheme {
        StandardSettingsSideSheet(
            visible = true,
            settings = previewSettings,
            onSettingChanged = {},
            onClose = {}
        )
    }
}

@Preview
@Composable
private fun SettingsSheetContentPreview() {
    OpenSimmerTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            SettingsSheetContent(
                settings = previewSettings,
                onSettingChanged = {},
                onClose = {},
                modifier = Modifier.width(PaneWidths.SettingsModalMax)
            )
        }
    }
}
