package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class InProcessCookTimerAlertsTest {

    private class RecordingRinger : CookTimerRinger {
        val rung = mutableListOf<String>()
        val silenced = mutableListOf<String>()
        override suspend fun ring(timer: CookTimerUi) { rung += timer.id }
        override fun silence(timerId: String) { silenced += timerId }
    }

    /** Wall-clock time that follows the test's virtual time, plus time spent [asleep]. */
    private class VirtualClock(private val scope: TestScope) : Clock {
        var asleep = 0L
        override fun now() = Instant.fromEpochMilliseconds(scope.testScheduler.currentTime + asleep)
    }

    private val ringer = RecordingRinger()

    private fun timer(id: String, deadline: Long?) = CookTimerUi(
        id = id,
        label = UiText.Dynamic("Simmer"),
        total = 10.minutes,
        deadlineEpochMillis = deadline,
        pausedRemainingMillis = if (deadline == null) 1_000L else null,
    )

    @Test
    fun ringsOnceAtTheDeadlineAndNotBefore() = runTest {
        val alerts = InProcessCookTimerAlerts(backgroundScope, ringer, VirtualClock(this))
        alerts.schedule(timer("a", deadline = 2_500))

        advanceTimeBy(2_499.milliseconds)
        runCurrent()
        assertThat(ringer.rung).isEmpty()

        advanceTimeBy(10.minutes)
        assertThat(ringer.rung).containsExactly("a")
    }

    @Test
    fun aCancelledTimerNeverRingsAndIsSilenced() = runTest {
        val alerts = InProcessCookTimerAlerts(backgroundScope, ringer, VirtualClock(this))
        alerts.schedule(timer("a", deadline = 2_500))
        alerts.cancel("a")

        advanceTimeBy(10.minutes)
        assertThat(ringer.rung).isEmpty()
        assertThat(ringer.silenced).containsExactly("a")
    }

    @Test
    fun reschedulingReplacesTheEarlierDeadline() = runTest {
        val alerts = InProcessCookTimerAlerts(backgroundScope, ringer, VirtualClock(this))
        alerts.schedule(timer("a", deadline = 2_000))
        alerts.schedule(timer("a", deadline = 5_000))

        advanceTimeBy(4_000.milliseconds)
        assertThat(ringer.rung).isEmpty()
        advanceTimeBy(10.minutes)
        assertThat(ringer.rung).containsExactly("a")
    }

    @Test
    fun aPausedTimerIsNotArmed() = runTest {
        val alerts = InProcessCookTimerAlerts(backgroundScope, ringer, VirtualClock(this))
        alerts.schedule(timer("a", deadline = null))

        advanceTimeBy(10.minutes)
        assertThat(ringer.rung).isEmpty()
    }

    @Test
    fun ringsWithinASecondOfWakingWhenTheComputerSleptPastTheDeadline() = runTest {
        val clock = VirtualClock(this)
        val alerts = InProcessCookTimerAlerts(backgroundScope, ringer, clock)
        alerts.schedule(timer("a", deadline = 10.minutes.inWholeMilliseconds))
        runCurrent()

        clock.asleep = 20.minutes.inWholeMilliseconds
        advanceTimeBy(1_001.milliseconds)
        assertThat(ringer.rung).containsExactly("a")
    }
}
