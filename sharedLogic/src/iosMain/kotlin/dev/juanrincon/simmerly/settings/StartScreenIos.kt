package dev.juanrincon.simmerly.settings

import dev.juanrincon.simmerly.core.presentation.clockLabel
import dev.juanrincon.simmerly.settings.domain.ResolveStartDestination
import kotlinx.datetime.LocalTime

/** What the SwiftUI Start screen settings show from this side of the bridge. */
@Suppress("unused") // Used from Swift
object StartScreenIos {
    /** "8:00 PM" or "20:00", when "next planned meal" moves on to tomorrow. */
    fun eveningClock(): String = LocalTime(ResolveStartDestination.EVENING_HOUR, 0).clockLabel()
}
