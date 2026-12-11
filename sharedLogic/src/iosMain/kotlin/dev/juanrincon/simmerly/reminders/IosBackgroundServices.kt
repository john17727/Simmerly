package dev.juanrincon.simmerly.reminders

import dev.juanrincon.simmerly.di.simmerlyKoin
import dev.juanrincon.simmerly.reminders.domain.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * What runs for the app's whole life on iOS, the counterpart of the Android `Application`: keeps
 * the reminders in step with the settings and the plan, and the background refresh behind them.
 */
object IosBackgroundServices {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    private val reminders: Reminders get() = simmerlyKoin.koin.get()

    /** Once per process, after Koin has started. */
    fun start() {
        if (started) return
        started = true
        reminders.start(scope)
    }

    /** Back in the foreground: plans again from today, since days may have passed. */
    fun onForeground() {
        if (!started) return
        scope.launch { reminders.reschedule() }
    }

    /** The background app refresh: fetches the coming days of the plan and words the reminders again. */
    suspend fun refreshForReminders(): Boolean {
        val fetched = reminders.refreshPlan()
        reminders.reschedule()
        return fetched
    }
}
