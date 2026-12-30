package dev.juanrincon.opensimmer.recipes.presentation.cookmode.models

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.ParsedDuration
import kotlin.time.Duration

/** One of the times a step names (or has set in the editor), offered as a timer to start. */
data class StepTimerUi(
    val stepId: String,
    /** Which of the step's times this is. */
    val slot: Int,
    /** What the timer will be called: the step's name. */
    val label: UiText,
    val time: ParsedDuration,
    /** Set in the editor, rather than read out of the text. */
    val setByHand: Boolean,
    /** What the cook can choose from. Just the one, unless [time] is a range. */
    val options: List<Duration>,
    /** What Start uses: the cook's pick, or the shortest. Start short, taste, add a minute. */
    val selected: Duration,
) {
    /** `Duration` bridges to Swift as an opaque raw Long, so these are the numbers it wants. */
    @Suppress("unused") // Used from Swift
    val optionsMillis: List<Long> get() = options.map { it.inWholeMilliseconds }

    @Suppress("unused") // Used from Swift
    val selectedMillis: Long get() = selected.inWholeMilliseconds
}
