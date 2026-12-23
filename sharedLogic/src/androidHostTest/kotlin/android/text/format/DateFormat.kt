package android.text.format

import java.util.Locale

/**
 * Stands in for the framework's class, which only throws in host tests. It knows the US patterns
 * for the fields the app asks for; `DateTextTest` covers other regions on the JVM.
 */
object DateFormat {
    @JvmStatic
    fun getBestDateTimePattern(locale: Locale, skeleton: String): String = when (skeleton) {
        "MMMd" -> "MMM d"
        "MMMMd" -> "MMMM d"
        "yMMMd" -> "MMM d, y"
        "yMMMM" -> "MMMM y"
        "MMMEd" -> "EEE, MMM d"
        "yMMMEd" -> "EEE, MMM d, y"
        "MMMEEEEd" -> "EEEE, MMM d"
        "MMMMEEEEd" -> "EEEE, MMMM d"
        "yMMMMEEEEd" -> "EEEE, MMMM d, y"
        "jm", "hm" -> "h:mm a"
        "Hm" -> "HH:mm"
        else -> error("No pattern for $skeleton in $locale")
    }
}
