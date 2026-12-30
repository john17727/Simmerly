package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock

/** Shows and sounds a finished timer. */
interface CookTimerRinger {
    suspend fun ring(timer: CookTimerUi)
    fun silence(timerId: String)
}

/**
 * Desktop's timers, which ring for as long as the app is open. [scope] has to outlive Cook Mode:
 * leaving it keeps timers running.
 */
class InProcessCookTimerAlerts(
    private val scope: CoroutineScope,
    private val ringer: CookTimerRinger,
    private val clock: Clock = Clock.System,
) : CookTimerAlerts {

    private val jobs = ConcurrentHashMap<String, Job>()

    override fun schedule(timer: CookTimerUi) {
        val deadline = timer.deadlineEpochMillis ?: return // paused, nothing to arm
        val job = scope.launch {
            // Looks at the clock again every second, because delay() can stand still while a laptop sleeps.
            while (true) {
                val remaining = deadline - clock.now().toEpochMilliseconds()
                if (remaining <= 0) break
                delay(minOf(remaining, MAX_WAIT_MILLIS))
            }
            ringer.ring(timer)
        }
        jobs.put(timer.id, job)?.cancel()
    }

    override fun cancel(timerId: String) {
        jobs.remove(timerId)?.cancel()
        ringer.silence(timerId)
    }

    private companion object {
        const val MAX_WAIT_MILLIS = 1_000L
    }
}
