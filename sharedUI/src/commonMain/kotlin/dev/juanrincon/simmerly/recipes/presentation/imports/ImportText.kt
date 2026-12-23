package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.ui.graphics.vector.ImageVector
import dev.juanrincon.simmerly.offline.domain.formatBytes
import dev.juanrincon.simmerly.recipes.imports.domain.ImportError
import dev.juanrincon.simmerly.recipes.imports.domain.ImportFile
import dev.juanrincon.simmerly.recipes.imports.domain.ImportLinks
import dev.juanrincon.simmerly.recipes.imports.domain.ImportSource
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.kind
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/** What an import is made from, in the two lines of its card. */
internal data class SourceText(val icon: ImageVector, val title: String, val sub: String)

internal fun ImportSource.text(): SourceText = when (this) {
    is ImportSource.Link -> linkText(url)
    is ImportSource.Page -> url?.let { linkText(it).copy(sub = if (PAGE_BROWSER_SUPPORTED) "Page opened on this device" else "Page saved from your browser") }
        ?: SourceText(Icons.Outlined.Code, "Page code", "HTML or JSON you copied from a site")
    is ImportSource.Ai -> when {
        photos.isNotEmpty() ->
            SourceText(Icons.Outlined.PhotoCamera, count(photos.size, "photo"), "Read together as one recipe")
        documents.isNotEmpty() -> documents.first().text()
        else -> SourceText(
            Icons.AutoMirrored.Outlined.Notes,
            "Pasted text",
            text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
        )
    }
    is ImportSource.Archive -> file.text()
    is ImportSource.Several ->
        SourceText(Icons.AutoMirrored.Outlined.PlaylistAdd, count(links.size, "link"), "Imported one after another")
}

internal fun linkText(url: String): SourceText {
    val short = ImportLinks.display(url)
    return SourceText(Icons.Outlined.Link, short.substringBefore('/'), short)
}

internal fun ImportFile.text(): SourceText = when (kind) {
    ImportFileKind.Archive -> SourceText(Icons.Outlined.FolderZip, name, "Exported from Mealie")
    else -> SourceText(
        Icons.Outlined.Description,
        name,
        listOf(extension.uppercase(), formatBytes(bytes.size.toLong())).filter { it.isNotEmpty() }.joinToString(", "),
    )
}

internal fun count(n: Int, one: String): String = if (n == 1) "1 $one" else "$n ${one}s"

/** What went wrong, for the ways in that show it above their form. */
internal fun ImportError.text(way: ImportWay): String = when (this) {
    ImportError.NoRecipe -> when (way) {
        ImportWay.Photos ->
            "Your server couldn’t find a recipe in these photos. Try again with the whole page in view, in good light."
        ImportWay.Text -> "Your server couldn’t find a recipe in this text. Check that the ingredients and steps are in it."
        ImportWay.File -> "Your server couldn’t find a recipe in this file."
        ImportWay.Link, ImportWay.Several -> "Your server couldn’t find a recipe there."
    }
    ImportError.SiteUnreachable -> "Your server couldn’t open the site."
    ImportError.TooLarge ->
        if (way == ImportWay.Photos) "These photos are too big for your server. Try fewer of them."
        else "That’s too big for your server."
    ImportError.NotAllowed -> "Your account isn’t allowed to add recipes on this server."
    ImportError.Unsupported -> "Your server’s version of Mealie can’t import this way. Updating it should help."
    ImportError.Lost ->
        "The connection to your server dropped and no recipe has turned up since. Check your recipes before trying again."
    ImportError.Unreachable -> "Simmerly can’t reach your server right now."
    is ImportError.Rejected -> message?.let { "Your server said: $it" } ?: "Your server couldn’t import this. Try again."
}

/** "Dec 16", with the year when it isn't this one. */
internal fun Instant.shortDate(now: Instant = Clock.System.now(), zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val date = toLocalDateTime(zone).date
    val year = if (date.year == now.toLocalDateTime(zone).date.year) "" else ", ${date.year}"
    return "${date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${date.day}$year"
}

/** "Today at 6:42 PM", "Dec 16 at 18:42". */
internal fun Instant.dayAndTime(
    is24Hour: Boolean,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): String {
    val at = toLocalDateTime(zone)
    val day = if (at.date == now.toLocalDateTime(zone).date) "Today" else shortDate(now, zone)
    return "$day at ${at.clock(is24Hour)}"
}

private fun LocalDateTime.clock(is24Hour: Boolean): String {
    val minutes = minute.toString().padStart(2, '0')
    if (is24Hour) return "${hour.toString().padStart(2, '0')}:$minutes"
    return "${(hour % 12).let { if (it == 0) 12 else it }}:$minutes ${if (hour < 12) "AM" else "PM"}"
}
