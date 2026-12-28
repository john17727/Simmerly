package dev.juanrincon.opensimmer.offline.data

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** Application Support: kept, backed up by default, and never shown in the Files app. */
@OptIn(ExperimentalForeignApi::class)
internal fun iosOfflinePhotoDirectory(): String {
    val base = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(base?.path) + "/offline/photos"
}
