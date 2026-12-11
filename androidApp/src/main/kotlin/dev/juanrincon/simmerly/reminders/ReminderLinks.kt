package dev.juanrincon.simmerly.reminders

import android.net.Uri
import dev.juanrincon.simmerly.navigation.app.AppDeepLinks
import kotlinx.datetime.LocalDate

/**
 * The deep links a reminder opens (see [AppDeepLinks], which matches them), each carrying its
 * notification's id as `?n=` so tapping an action can dismiss it.
 */
object ReminderLinks {
    private const val NOTIFICATION = "n"

    fun plan(date: LocalDate, notificationId: Int): Uri = build(AppDeepLinks.PLAN, date.toString(), notificationId)
    fun cart(date: LocalDate, notificationId: Int): Uri = build(AppDeepLinks.CART, date.toString(), notificationId)
    fun recipe(recipeId: String, notificationId: Int): Uri = build(AppDeepLinks.RECIPE, recipeId, notificationId)

    /** The reminder's notification id, or null when [uri] isn't a reminder link. */
    fun notificationId(uri: Uri): Int? {
        if (uri.scheme != AppDeepLinks.SCHEME || uri.host != AppDeepLinks.REMINDER_HOST) return null
        return uri.getQueryParameter(NOTIFICATION)?.toIntOrNull()
    }

    private fun build(kind: String, value: String, notificationId: Int): Uri = Uri.Builder()
        .scheme(AppDeepLinks.SCHEME)
        .authority(AppDeepLinks.REMINDER_HOST)
        .appendPath(kind)
        .appendPath(value)
        .appendQueryParameter(NOTIFICATION, notificationId.toString())
        .build()
}
