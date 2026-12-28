package dev.juanrincon.opensimmer.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.juanrincon.opensimmer.MainActivity
import dev.juanrincon.opensimmer.R
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.reminders.domain.ReminderContent
import java.net.HttpURLConnection
import java.net.URL

/** Posts reminder notifications. Taps come back to [MainActivity] as `opensimmer://reminder/…` links. */
class ReminderNotifier(private val context: Context) {

    fun createChannel() {
        // Channels exist from API 26; the compat call does nothing below that.
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.getString(R.string.reminders_channel_name))
            .setDescription(context.getString(R.string.reminders_channel_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    suspend fun post(content: ReminderContent) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val id = NOTIFICATION_BASE_ID + content.kind.ordinal
        val body = content.body.asStringSuspend()
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(content.title.asStringSuspend())
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open(ReminderLinks.plan(content.date, id), requestCode = id))
        content.imageUrl?.let(::loadBitmap)?.let(builder::setLargeIcon)
        content.recipeId?.let { recipeId ->
            builder.addAction(
                0,
                context.getString(R.string.reminders_action_view_recipe),
                open(ReminderLinks.recipe(recipeId, id), requestCode = id * 10 + 1),
            )
        }
        if (content.addToList) {
            builder.addAction(
                0,
                context.getString(R.string.reminders_action_add_to_list),
                open(ReminderLinks.cart(content.date, id), requestCode = id * 10 + 2),
            )
        }
        @Suppress("MissingPermission") // Checked above.
        manager.notify(id, builder.build())
    }

    private fun open(link: Uri, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The recipe thumbnail, if it loads quickly; the notification goes out without it otherwise. */
    private fun loadBitmap(url: String): Bitmap? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = IMAGE_TIMEOUT_MS
            readTimeout = IMAGE_TIMEOUT_MS
        }
        try {
            connection.inputStream.use(BitmapFactory::decodeStream)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    companion object {
        const val CHANNEL_ID = "reminders"
        private const val NOTIFICATION_BASE_ID = 4100
        private const val IMAGE_TIMEOUT_MS = 3_000
    }
}
