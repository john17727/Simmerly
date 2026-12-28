package dev.juanrincon.opensimmer.recipes.presentation.cookmode.models

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.uiText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** A duration a cook might want to start a timer for, offered as a tappable preset in the "New
 * timer" sheet — either detected in one of the recipe's steps, or a fixed quick pick. */
data class TimerPreset(
    val duration: Duration,
    val label: UiText
) {
    /** [duration] in milliseconds. `Duration` bridges to Swift as an opaque raw Long (Kotlin's
     * internal encoding, not a millisecond count), so Swift can't do arithmetic on [duration]
     * directly — this is the number it actually wants. */
    @Suppress("unused") // Used from Swift
    val durationMillis: Long get() = duration.inWholeMilliseconds
}

private val QUICK_PICK_MINUTES = listOf(1, 5)

/** Every duration set on or detected in a step anywhere in the recipe, deduplicated, plus a couple of fixed quick
 * picks so the sheet is never empty even for a recipe with no detectable durations. */
fun List<CookStepUi>.toTimerPresets(): List<TimerPreset> {
    val detected = flatMap { step ->
        val firstIngredientLabel = step.ingredients.firstOrNull()?.plainDisplay
        step.detectedDurations.map { parsed ->
            val durationLabel = formatPresetDuration(parsed.duration)
            TimerPreset(
                duration = parsed.duration,
                label = if (firstIngredientLabel != null) {
                    listOf(durationLabel, firstIngredientLabel.asUiText()).joined(" · ")
                } else {
                    durationLabel
                }
            )
        }
    }
    val quickPicks = QUICK_PICK_MINUTES.map { minutes ->
        TimerPreset(duration = minutes.minutes, label = formatPresetDuration(minutes.minutes))
    }
    return (detected + quickPicks).distinctBy { it.duration to it.label }
}

private fun formatPresetDuration(duration: Duration): UiText {
    val minutes = duration.inWholeMinutes
    val seconds = duration.inWholeSeconds % 60
    return when {
        minutes > 0 && seconds == 0L -> uiText(StringKey.DurationMinutes, minutes)
        minutes > 0 -> uiText(StringKey.DurationMinutesSeconds, minutes, seconds)
        else -> uiText(StringKey.DurationSeconds, seconds)
    }
}
