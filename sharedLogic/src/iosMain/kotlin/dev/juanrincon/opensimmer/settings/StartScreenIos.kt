package dev.juanrincon.opensimmer.settings

import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.settings.domain.ResolveStartDestination
import kotlinx.datetime.LocalTime

/** What the SwiftUI Start screen settings show from this side of the bridge. */
@Suppress("unused") // Used from Swift
object StartScreenIos {
    /** "8:00 PM" or "20:00", when "next planned meal" moves on to tomorrow. */
    fun eveningClock(): String = LocalTime(ResolveStartDestination.EVENING_HOUR, 0).clockLabel()
}
