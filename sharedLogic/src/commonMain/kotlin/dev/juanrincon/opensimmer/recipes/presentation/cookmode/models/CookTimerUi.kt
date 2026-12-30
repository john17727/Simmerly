package dev.juanrincon.opensimmer.recipes.presentation.cookmode.models

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A cooking timer, deadline-based rather than tick-based: while running, [deadlineEpochMillis]
 * is a fixed point in wall-clock time, so the remaining duration is always `deadline - now` and
 * needs no correction after backgrounding, a config change, or navigating between steps.
 *
 * Exactly one of [deadlineEpochMillis] / [pausedRemainingMillis] is non-null: running timers
 * carry a deadline, paused ones carry a frozen remaining duration.
 *
 * [stepId] and [slot] say which of a step's times it was started from; see [StepTimerUi]. Both are
 * null for a timer the cook made.
 */
data class CookTimerUi(
    val id: String,
    val label: UiText,
    val total: Duration,
    val deadlineEpochMillis: Long? = null,
    val pausedRemainingMillis: Long? = null,
    val stepId: String? = null,
    val slot: Int? = null,
    /** When the cook removed it. It stays around for a moment after that, so it can be undone. */
    val removedAtMillis: Long? = null,
) {
    val isPaused: Boolean get() = deadlineEpochMillis == null

    val isRemoved: Boolean get() = removedAtMillis != null

    /** Goes by "Timer", for want of a name. */
    val isUnnamed: Boolean get() = label == uiText(StringKey.TimerDefaultName)

    fun remaining(nowMillis: Long): Duration = when {
        deadlineEpochMillis != null -> (deadlineEpochMillis - nowMillis).coerceAtLeast(0L).milliseconds
        pausedRemainingMillis != null -> pausedRemainingMillis.milliseconds
        else -> total
    }

    fun isFinished(nowMillis: Long): Boolean = !isPaused && remaining(nowMillis) <= Duration.ZERO

    /** Whole minutes since it finished; 0 until then. */
    fun minutesSinceFinished(nowMillis: Long): Int =
        deadlineEpochMillis?.let { ((nowMillis - it).coerceAtLeast(0L) / 60_000L).toInt() } ?: 0

    /** Fraction of [total] still to go, in `[0f, 1f]`. */
    fun remainingFraction(nowMillis: Long): Float {
        if (total <= Duration.ZERO) return 0f
        return (remaining(nowMillis) / total).toFloat().coerceIn(0f, 1f)
    }

    /** [remaining] in milliseconds. `Duration` bridges to Swift as an opaque raw Long (Kotlin's
     * internal encoding, not a millisecond count), so Swift can't do arithmetic on it directly. */
    @Suppress("unused") // Used from Swift
    fun remainingMillis(nowMillis: Long): Long = remaining(nowMillis).inWholeMilliseconds
}

/** Finished timers first, then running ones by what's left, then paused ones. */
fun List<CookTimerUi>.inDisplayOrder(nowMillis: Long): List<CookTimerUi> = sortedWith(
    compareBy({ !it.isFinished(nowMillis) }, { it.isPaused }, { it.remaining(nowMillis) })
)
