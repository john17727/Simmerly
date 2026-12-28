package dev.juanrincon.opensimmer.reminders

import android.net.Uri
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import kotlinx.datetime.LocalDate

/** `opensimmer://reminder/<plan|cart>/<date>` and `opensimmer://reminder/recipe/<id>`, with `?n=<notification id>`. */
object ReminderLinks {
    private const val SCHEME = "opensimmer"
    private const val HOST = "reminder"
    private const val NOTIFICATION = "n"

    fun plan(date: LocalDate, notificationId: Int): Uri = build("plan", date.toString(), notificationId)
    fun cart(date: LocalDate, notificationId: Int): Uri = build("cart", date.toString(), notificationId)
    fun recipe(recipeId: String, notificationId: Int): Uri = build("recipe", recipeId, notificationId)

    /** Null when [uri] isn't a reminder link. */
    fun parse(uri: Uri): Pair<AppNavRequest, Int?>? {
        if (uri.scheme != SCHEME || uri.host != HOST) return null
        val [kind, value] = uri.pathSegments.takeIf { it.size == 2 } ?: return null
        val request = when (kind) {
            "plan" -> value.toDate()?.let { AppNavRequest.OpenMealPlan(it) }
            "cart" -> value.toDate()?.let { AppNavRequest.OpenMealPlan(it, openCart = true) }
            "recipe" -> AppNavRequest.OpenRecipe(value)
            else -> null
        } ?: return null
        return request to uri.getQueryParameter(NOTIFICATION)?.toIntOrNull()
    }

    private fun build(kind: String, value: String, notificationId: Int): Uri = Uri.Builder()
        .scheme(SCHEME)
        .authority(HOST)
        .appendPath(kind)
        .appendPath(value)
        .appendQueryParameter(NOTIFICATION, notificationId.toString())
        .build()

    private fun String.toDate(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()
}
