package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi

/**
 * Tells the cook a timer is done, with a notification and a sound, wherever they are: in Cook
 * Mode, elsewhere in the app, or with the phone locked. Timers outlive the Cook Mode screen, so
 * implementations hold their own alarms rather than relying on [CookModeViewModel].
 *
 * Each platform binds its own: `AndroidCookTimerAlerts` in androidApp, `IosCookTimerAlerts`, and
 * `InProcessCookTimerAlerts` on desktop.
 */
interface CookTimerAlerts {
    /** Arms the alert for [timer]'s deadline, replacing any earlier one for the same timer. */
    fun schedule(timer: CookTimerUi)

    /** Disarms the alert, and takes it down and quiets it if it already went off. */
    fun cancel(timerId: String)

    /**
     * Cook Mode saw [timer] reach its deadline. Only matters where the system's own alarm can be
     * late (Android without the exact alarm permission); must not alert twice for one finish.
     */
    fun finished(timer: CookTimerUi) = Unit
}

object NoOpCookTimerAlerts : CookTimerAlerts {
    override fun schedule(timer: CookTimerUi) = Unit
    override fun cancel(timerId: String) = Unit
}
