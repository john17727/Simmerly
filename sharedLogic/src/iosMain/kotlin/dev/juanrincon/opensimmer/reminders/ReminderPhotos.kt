package dev.juanrincon.opensimmer.reminders

import dev.juanrincon.opensimmer.offline.data.IosOfflineImages
import dev.juanrincon.opensimmer.reminders.domain.ReminderContent
import kotlinx.cinterop.ExperimentalForeignApi
import dev.juanrincon.opensimmer.core.data.remote.parseRecipeImageUrl
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToFile
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UserNotifications.UNNotificationAttachment

/**
 * The recipe photo a reminder shows, like the large icon on Android's. An attachment has to be a
 * file on the device when the notification is booked, so each recipe's photo is kept as a JPEG
 * (notifications don't take WebP) in Caches: from its offline copy when there is one, else
 * downloaded once. The system may clear Caches; the next booking fetches it again.
 */
@OptIn(ExperimentalForeignApi::class)
internal object ReminderPhotos {

    private val fileManager get() = NSFileManager.defaultManager

    private val directory: String by lazy {
        val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true)
            .firstOrNull() as? String ?: NSTemporaryDirectory()
        "$caches/reminder-photos".also {
            fileManager.createDirectoryAtPath(it, withIntermediateDirectories = true, attributes = null, error = null)
        }
    }

    /** Null when the reminder has no recipe photo or it can't be had now; it's sent without one. */
    fun attachmentFor(content: ReminderContent): UNNotificationAttachment? {
        val recipeId = content.recipeId ?: return null
        val jpeg = cachedJpeg(recipeId, content.imageUrl) ?: return null
        // The system moves the file into its own store, so it gets a copy.
        val copy = "${NSTemporaryDirectory()}reminder-${NSUUID().UUIDString}.jpg"
        if (!fileManager.copyItemAtPath(jpeg, toPath = copy, error = null)) return null
        return UNNotificationAttachment.attachmentWithIdentifier(
            identifier = "photo",
            URL = NSURL.fileURLWithPath(copy),
            options = null,
            error = null,
        )
    }

    private fun cachedJpeg(recipeId: String, url: String?): String? {
        // Named after the photo's key too, so a replaced photo is fetched again.
        val key = url?.let(::parseRecipeImageUrl)?.second
        val path = "$directory/${listOfNotNull(recipeId, key).joinToString("~")}.jpg"
        if (fileManager.fileExistsAtPath(path)) return path
        val data = (if (url == null) IosOfflineImages.pathForRecipe(recipeId) else IosOfflineImages.localPath(url))?.let { NSData.dataWithContentsOfFile(it) }
            ?: url?.let { NSURL.URLWithString(it) }?.let { NSData.dataWithContentsOfURL(it) }
            ?: return null
        val image = UIImage.imageWithData(data) ?: return null
        val jpeg = UIImageJPEGRepresentation(image, JPEG_QUALITY) ?: return null
        return path.takeIf { jpeg.writeToFile(it, atomically = true) }
    }

    private const val JPEG_QUALITY = 0.8
}
