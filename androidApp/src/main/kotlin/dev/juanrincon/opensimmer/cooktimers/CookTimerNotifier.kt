package dev.juanrincon.opensimmer.cooktimers

import android.Manifest
import android.app.ActivityManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.juanrincon.opensimmer.MainActivity
import dev.juanrincon.opensimmer.R

/**
 * A finished timer's notification and sound, at the alarm volume so a phone on silent still rings.
 * The notification's channel plays the sound, also while the app is open. Without permission to
 * notify, the app plays it itself, as long as it's on screen.
 */
class CookTimerNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    private val alarmAudio = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** By name, not number: a channel keeps this address for good, and R's numbers change between versions. */
    private val sound: Uri = Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(context.packageName)
        .appendPath("raw")
        .appendPath(context.resources.getResourceEntryName(R.raw.cook_timer))
        .build()

    /** What the app is playing itself, and for which timer. */
    private var playing: Pair<String, Ringtone>? = null

    fun createChannel() {
        // Channels exist from API 26; the compat call does nothing below that.
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.cook_timers_channel_name))
            .setDescription(context.getString(R.string.cook_timers_channel_description))
            .setSound(sound, alarmAudio)
            .setVibrationEnabled(true)
            .build()
        manager.createNotificationChannel(channel)
    }

    fun ring(timerId: String, label: String) {
        if (!canNotify()) {
            if (isOnScreen()) play(timerId)
            return
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(context.getString(R.string.cook_timers_finished))
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(open)
            // Below API 26, where there's no channel to say so.
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(sound, AudioManager.STREAM_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .build()
        @Suppress("MissingPermission") // Checked in canNotify.
        manager.notify(timerId, NOTIFICATION_ID, notification)
    }

    /** Takes the notification down, which also stops its sound. */
    fun silence(timerId: String) {
        manager.cancel(timerId, NOTIFICATION_ID)
        synchronized(this) {
            val [id, ringtone] = playing ?: return
            if (id != timerId) return
            ringtone.stop()
            playing = null
        }
    }

    private fun play(timerId: String) = synchronized(this) {
        playing?.second?.stop()
        val ringtone = RingtoneManager.getRingtone(context, sound) ?: return@synchronized
        ringtone.audioAttributes = alarmAudio
        ringtone.play()
        playing = timerId to ringtone
    }

    private fun canNotify(): Boolean = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED)

    private fun isOnScreen(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private companion object {
        const val CHANNEL_ID = "cook_timers"

        /** One number for every timer; the timer's id is the tag that tells them apart. */
        const val NOTIFICATION_ID = 4200
    }
}
