package dev.juanrincon.opensimmer.core.local

import java.io.File

/**
 * Where the desktop app keeps everything it saves: the database, the session and settings, and
 * photos. It is in the person's home folder because the system clears its temp folder.
 */
internal fun desktopDataDirectory(home: File = File(System.getProperty("user.home"))): File =
    home.resolve(".opensimmer").apply { mkdirs() }
