package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.profile.presentation.components.PreviewStage
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.RecipeTextSize
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import dev.juanrincon.opensimmer.theme.LocalRecipeTextScale
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.theme.palette
import dev.juanrincon.opensimmer.theme.rememberDynamicColorScheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.*
import opensimmer.shared.generated.resources.Res

/** Appearance as its own phone screen: back arrow, serif title, then the settings. */
@Composable
fun AppearanceRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    AppearanceScreen(
        settings = settings,
        onThemeMode = viewModel::onThemeModeSelected,
        onPureBlack = viewModel::onPureBlackChanged,
        onDynamicColor = viewModel::onDynamicColorChanged,
        onAccent = viewModel::onAccentSelected,
        onRecipeTextSize = viewModel::onRecipeTextSizeSelected,
        onBack = onBack,
        modifier = modifier,
    )
}

/** The phone screen drawn from state. */
@Composable
internal fun AppearanceScreen(
    settings: DeviceSettings,
    onThemeMode: (ThemeMode) -> Unit,
    onPureBlack: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onAccent: (AccentColor) -> Unit,
    onRecipeTextSize: (RecipeTextSize) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_appearance_title),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        AppearanceBody(
            settings = settings,
            onThemeMode = onThemeMode,
            onPureBlack = onPureBlack,
            onDynamicColor = onDynamicColor,
            onAccent = onAccent,
            onRecipeTextSize = onRecipeTextSize,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()),
        )
    }
}

/** The Appearance settings without a header, so the two-pane layout can supply its own. */
@Composable
fun AppearancePaneRoute(
    modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    AppearanceBody(
        settings = settings,
        onThemeMode = viewModel::onThemeModeSelected,
        onPureBlack = viewModel::onPureBlackChanged,
        onDynamicColor = viewModel::onDynamicColorChanged,
        onAccent = viewModel::onAccentSelected,
        onRecipeTextSize = viewModel::onRecipeTextSizeSelected,
        modifier = modifier,
    )
}

@Composable
internal fun AppearanceBody(
    settings: DeviceSettings,
    onThemeMode: (ThemeMode) -> Unit,
    onPureBlack: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onAccent: (AccentColor) -> Unit,
    onRecipeTextSize: (RecipeTextSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val darkNow = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val dynamicSupported = rememberDynamicColorScheme(darkNow) != null

    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 32.dp),
    ) {
        RecipePreview()

        GroupLabel(stringResource(Res.string.profile_appearance_theme)) {
            ThemeSelector(settings.themeMode, onThemeMode)
            Text(
                stringResource(
                    when (settings.themeMode) {
                        ThemeMode.System -> Res.string.profile_theme_note_system
                        ThemeMode.Light -> Res.string.profile_theme_note_light
                        ThemeMode.Dark -> Res.string.profile_theme_note_dark
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            SwitchRow(
                icon = Icons.Rounded.Contrast,
                title = stringResource(Res.string.profile_pure_black),
                subtitle = stringResource(Res.string.profile_pure_black_sub),
                checked = settings.pureBlack,
                onCheckedChange = onPureBlack,
                enabled = darkNow,
            )
        }

        GroupLabel(stringResource(Res.string.profile_appearance_color)) {
            if (dynamicSupported) {
                SwitchRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = stringResource(Res.string.profile_dynamic_color_title),
                    subtitle = stringResource(Res.string.profile_dynamic_color_sub),
                    checked = settings.dynamicColor,
                    onCheckedChange = onDynamicColor,
                )
            }
            val accentsEnabled = !(dynamicSupported && settings.dynamicColor)
            Text(
                stringResource(Res.string.profile_accent),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp).alpha(if (accentsEnabled) 1f else 0.45f),
            ) {
                AccentColor.entries.forEach { accent ->
                    AccentSwatch(
                        accent = accent,
                        selected = settings.accent == accent,
                        enabled = accentsEnabled,
                        onClick = { onAccent(accent) },
                    )
                }
            }
            if (!accentsEnabled) {
                Text(
                    stringResource(Res.string.profile_accent_note_dynamic),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        GroupLabel(stringResource(Res.string.profile_appearance_recipe_text)) {
            TextSizeSlider(settings.recipeTextSize, onRecipeTextSize)
        }
    }
}

@Composable
private fun GroupLabel(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Light, dark and system as a connected button group; the checked button rounds fully. */
@Composable
private fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val haptics = rememberAppHaptics()
    val options = listOf(
        Triple(ThemeMode.System, Icons.Rounded.BrightnessAuto, Res.string.profile_theme_label_system),
        Triple(ThemeMode.Light, Icons.Rounded.LightMode, Res.string.profile_theme_label_light),
        Triple(ThemeMode.Dark, Icons.Rounded.DarkMode, Res.string.profile_theme_label_dark),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, [mode, icon, label] ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = {
                    if (it) haptics.tick()
                    onSelect(mode)
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(icon, null, Modifier.size(ToggleButtonDefaults.IconSize))
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(stringResource(label))
            }
        }
    }
}

@Composable
private fun AccentSwatch(accent: AccentColor, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val palette = accent.palette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(56.dp)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(palette.primary),
        ) {
            if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(22.dp), tint = androidx.compose.ui.graphics.Color.White)
        }
        Text(
            accent.label(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun TextSizeSlider(selected: RecipeTextSize, onSelect: (RecipeTextSize) -> Unit) {
    val sizes = RecipeTextSize.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.profile_text_size),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(selected.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("A", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val sliderState = rememberSliderState(
                value = selected.ordinal.toFloat(),
                steps = sizes.size - 2,
                trackRange = 0f..sizes.lastIndex.toFloat(),
            )
            // The setting is the source of truth; keep the thumb on it when it changes elsewhere.
            sliderState.value = selected.ordinal.toFloat()
            Slider(
                state = sliderState,
                onValueChange = { onSelect(sizes[it.toInt().coerceIn(0, sizes.lastIndex)]) },
                modifier = Modifier.weight(1f),
            )
            Text("A", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            stringResource(Res.string.profile_text_size_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A sample recipe card that restyles live as the settings change. */
@Composable
private fun RecipePreview() {
    PreviewStage(
        caption = stringResource(Res.string.profile_appearance_preview),
        cardSpacing = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.foundation.Image(
                painter = painterResource(Res.drawable.recipe_1),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(MaterialTheme.shapes.small),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.profile_preview_recipe_title), style = MaterialTheme.typography.titleMedium)
                Row {
                    repeat(5) {
                        Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Text(
            stringResource(Res.string.profile_preview_recipe_body),
            style = MaterialTheme.typography.bodyMedium.let {
                it.copy(fontSize = it.fontSize * LocalRecipeTextScale.current, lineHeight = it.lineHeight * LocalRecipeTextScale.current)
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PreviewPill(Icons.Rounded.DinnerDining, stringResource(Res.string.profile_preview_dinner), filled = false)
            PreviewPill(Icons.Rounded.PlayArrow, stringResource(Res.string.profile_preview_start_cooking), filled = true)
        }
    }
}

@Composable
private fun PreviewPill(icon: ImageVector, label: String, filled: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (filled) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        contentColor = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (filled) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(icon, null, Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Preview
@Composable
private fun AppearanceLightPreview() =
    AppearancePreview(DeviceSettings(themeMode = ThemeMode.Light, dynamicColor = false))

@Preview
@Composable
private fun AppearanceDarkPreview() = AppearancePreview(
    DeviceSettings(
        themeMode = ThemeMode.Dark,
        pureBlack = true,
        dynamicColor = false,
        accent = AccentColor.Ocean,
        recipeTextSize = RecipeTextSize.Large,
    )
)

@Composable
private fun AppearancePreview(settings: DeviceSettings) = OpenSimmerTheme(
    darkTheme = settings.themeMode == ThemeMode.Dark,
    accent = settings.accent,
    pureBlack = settings.pureBlack,
    recipeTextScale = settings.recipeTextSize.scale,
) {
    AppearanceScreen(
        settings = settings,
        onThemeMode = {}, onPureBlack = {}, onDynamicColor = {}, onAccent = {}, onRecipeTextSize = {}, onBack = {},
    )
}
