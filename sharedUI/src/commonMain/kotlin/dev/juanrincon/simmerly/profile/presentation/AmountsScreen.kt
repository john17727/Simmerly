package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.StepperPill
import dev.juanrincon.simmerly.core.presentation.StepperPillSize
import dev.juanrincon.simmerly.core.presentation.rememberAppHaptics
import dev.juanrincon.simmerly.core.utils.AmountUnit
import dev.juanrincon.simmerly.core.utils.formatAmount
import dev.juanrincon.simmerly.profile.presentation.components.RadioOption
import dev.juanrincon.simmerly.profile.presentation.components.RadioSection
import dev.juanrincon.simmerly.profile.presentation.components.SettingsCard
import dev.juanrincon.simmerly.profile.presentation.components.SettingsSection
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.simmerly.profile.presentation.components.SwitchRow
import dev.juanrincon.simmerly.settings.domain.AmountFormat
import dev.juanrincon.simmerly.settings.domain.NumberStyle
import dev.juanrincon.simmerly.settings.domain.UnitStyle
import dev.juanrincon.simmerly.settings.presentation.AmountsViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

/** Amounts as its own phone screen. */
@Composable
fun AmountsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AmountsViewModel = koinViewModel(),
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_amounts),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        AmountsContent(
            viewModel,
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        )
    }
}

/** The Amounts setting without a header, so the two-pane layout can supply its own. */
@Composable
fun AmountsContent(
    viewModel: AmountsViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    val format by viewModel.format.collectAsState()
    AmountsBody(
        format = format,
        onNumbers = viewModel::onNumberStyleSelected,
        onUnits = viewModel::onUnitStyleSelected,
        onRound = viewModel::onRoundWhenScaledChanged,
        modifier = modifier,
    )
}

@Composable
internal fun AmountsBody(
    format: AmountFormat,
    onNumbers: (NumberStyle) -> Unit,
    onUnits: (UnitStyle) -> Unit,
    onRound: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 32.dp),
    ) {
        AmountsPreview(format)

        SettingsSection(
            heading = stringResource(Res.string.amounts_numbers),
            footnote = stringResource(Res.string.amounts_numbers_note),
        ) {
            NumberStyleSelector(format.numbers, onNumbers)
        }

        RadioSection(
            heading = stringResource(Res.string.amounts_units),
            options = listOf(
                RadioOption(UnitStyle.Short, Res.string.amounts_units_short, stringResource(Res.string.amounts_units_short_sub)),
                RadioOption(UnitStyle.SpelledOut, Res.string.amounts_units_spelled_out, stringResource(Res.string.amounts_units_spelled_out_sub)),
                RadioOption(UnitStyle.SameAsMealie, Res.string.amounts_units_mealie, stringResource(Res.string.amounts_units_mealie_sub)),
            ),
            selected = format.units,
            onSelect = onUnits,
        )

        SettingsSection(
            heading = stringResource(Res.string.amounts_scaling),
            footnote = stringResource(Res.string.amounts_scaling_note),
        ) {
            SettingsCard {
                SwitchRow(
                    icon = Icons.Rounded.Straighten,
                    title = stringResource(Res.string.amounts_round),
                    subtitle = stringResource(
                        when (format.numbers) {
                            NumberStyle.Fractions -> Res.string.amounts_round_fractions_sub
                            NumberStyle.Decimals -> Res.string.amounts_round_decimals_sub
                        }
                    ),
                    checked = format.roundWhenScaled,
                    onCheckedChange = onRound,
                )
            }
        }
    }
}

/** Fractions or decimals as a connected button group; the checked button rounds fully. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NumberStyleSelector(selected: NumberStyle, onSelect: (NumberStyle) -> Unit) {
    val haptics = rememberAppHaptics()
    val options = listOf(NumberStyle.Fractions to "½", NumberStyle.Decimals to "0.5")
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, (style, glyph) ->
            ToggleButton(
                checked = style == selected,
                onCheckedChange = {
                    if (it) haptics.tick()
                    onSelect(style)
                },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                modifier = Modifier.weight(1f).semantics {
                    role = Role.RadioButton
                    this.selected = style == selected
                },
            ) {
                Text(glyph, fontWeight = FontWeight.SemiBold, modifier = Modifier.clearAndSetSemantics { })
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(stringResource(style.label()))
            }
        }
    }
}

/** One line of the preview recipe; a null [quantity] is a line without an amount. */
private data class PreviewLine(val quantity: Double?, val unit: AmountUnit?, val food: StringResource)

private const val PREVIEW_SERVINGS = 4

// "cup" isn't abbreviated on a stock Mealie server, the others are, so "Same as Mealie" shows a mix.
private val PREVIEW_LINES = listOf(
    PreviewLine(1.5, AmountUnit("cup", "cups", abbreviation = "cup"), Res.string.amounts_preview_flour),
    PreviewLine(2.0, AmountUnit("tablespoon", "tablespoons", "tbsp", useAbbreviation = true), Res.string.amounts_preview_oil),
    PreviewLine(0.25, AmountUnit("teaspoon", "teaspoons", "tsp", useAbbreviation = true), Res.string.amounts_preview_salt),
    PreviewLine(1.5, AmountUnit("pound", "pounds", "lb", useAbbreviation = true), Res.string.amounts_preview_chicken),
    PreviewLine(3.0, null, Res.string.amounts_preview_garlic),
    PreviewLine(null, null, Res.string.amounts_preview_to_taste),
)

/** A sample ingredient list written with the current setting, scalable to try rounding. */
@Composable
private fun AmountsPreview(format: AmountFormat) {
    var servings by rememberSaveable { mutableIntStateOf(PREVIEW_SERVINGS) }
    val scale = servings.toDouble() / PREVIEW_SERVINGS
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    stringResource(Res.string.amounts_preview_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                StepperPill(
                    label = pluralStringResource(Res.plurals.amounts_preview_servings, servings, servings),
                    onDecrease = { servings = (servings - 1).coerceAtLeast(1) },
                    onIncrease = { servings += 1 },
                    decreaseDescription = stringResource(Res.string.amounts_preview_fewer),
                    increaseDescription = stringResource(Res.string.amounts_preview_more),
                    canDecrease = servings > 1,
                    size = StepperPillSize.Compact,
                    labelMinWidth = 76.dp,
                )
            }
            PREVIEW_LINES.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                ) {
                    line.quantity?.let { quantity ->
                        Text(
                            formatAmount(quantity * scale, line.unit, format, scaled = servings != PREVIEW_SERVINGS),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                    Text(stringResource(line.food), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text(
                stringResource(Res.string.amounts_preview_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

internal fun NumberStyle.label(): StringResource = when (this) {
    NumberStyle.Fractions -> Res.string.amounts_numbers_fractions
    NumberStyle.Decimals -> Res.string.amounts_numbers_decimals
}
