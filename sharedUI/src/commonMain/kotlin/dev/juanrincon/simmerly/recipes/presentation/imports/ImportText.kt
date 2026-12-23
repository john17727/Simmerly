package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.offline.domain.formatBytes
import dev.juanrincon.simmerly.recipes.imports.domain.ImportError
import dev.juanrincon.simmerly.recipes.imports.domain.ImportFile
import dev.juanrincon.simmerly.recipes.imports.domain.ImportLinks
import dev.juanrincon.simmerly.recipes.imports.domain.ImportSource
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.ImportText
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.kind
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_today
import simmerly.shared.generated.resources.import_day_at_time
import simmerly.shared.generated.resources.import_exported_from_mealie
import simmerly.shared.generated.resources.import_html_or_json_you_copied_from
import simmerly.shared.generated.resources.import_imported_one_after_another
import simmerly.shared.generated.resources.import_links
import simmerly.shared.generated.resources.import_page_code
import simmerly.shared.generated.resources.import_page_opened_on_this_device
import simmerly.shared.generated.resources.import_page_saved_from_your_browser
import simmerly.shared.generated.resources.import_pasted_text
import simmerly.shared.generated.resources.import_photos
import simmerly.shared.generated.resources.import_read_together_as_one_recipe
import kotlin.time.Clock
import kotlin.time.Instant

/** What an import is made from, in the two lines of its card. */
internal data class SourceText(val icon: ImageVector, val title: String, val sub: String)

@Composable
internal fun ImportSource.text(): SourceText = when (this) {
    is ImportSource.Link -> linkText(url)
    is ImportSource.Page -> url?.let { linkText(it).copy(sub = if (PAGE_BROWSER_SUPPORTED) stringResource(Res.string.import_page_opened_on_this_device) else stringResource(Res.string.import_page_saved_from_your_browser)) }
        ?: SourceText(Icons.Outlined.Code, stringResource(Res.string.import_page_code), stringResource(Res.string.import_html_or_json_you_copied_from))
    is ImportSource.Ai -> when {
        photos.isNotEmpty() ->
            SourceText(Icons.Outlined.PhotoCamera, pluralStringResource(Res.plurals.import_photos, photos.size, photos.size), stringResource(Res.string.import_read_together_as_one_recipe))
        documents.isNotEmpty() -> documents.first().text()
        else -> SourceText(
            Icons.AutoMirrored.Outlined.Notes,
            stringResource(Res.string.import_pasted_text),
            text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
        )
    }
    is ImportSource.Archive -> file.text()
    is ImportSource.Several ->
        SourceText(Icons.AutoMirrored.Outlined.PlaylistAdd, pluralStringResource(Res.plurals.import_links, links.size, links.size), stringResource(Res.string.import_imported_one_after_another))
}

internal fun linkText(url: String): SourceText {
    val short = ImportLinks.display(url)
    return SourceText(Icons.Outlined.Link, short.substringBefore('/'), short)
}

@Composable
internal fun ImportFile.text(): SourceText = when (kind) {
    ImportFileKind.Archive -> SourceText(Icons.Outlined.FolderZip, name, stringResource(Res.string.import_exported_from_mealie))
    else -> SourceText(
        Icons.Outlined.Description,
        name,
        listOf(extension.uppercase(), formatBytes(bytes.size.toLong())).filter { it.isNotEmpty() }.joinToString(", "),
    )
}

@Composable
internal fun ImportError.text(way: ImportWay): String = ImportText.error(this, way).asString()

/** "Dec 16", with the year when it isn't this one. */
internal fun Instant.shortDate(now: Instant = Clock.System.now(), zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val date = toLocalDateTime(zone).date
    val year = if (date.year == now.toLocalDateTime(zone).date.year) "" else ", ${date.year}"
    return "${date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${date.day}$year"
}

/** "Today at 6:42 PM", "Dec 16 at 18:42". */
@Composable
internal fun Instant.dayAndTime(
    is24Hour: Boolean,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): String {
    val at = toLocalDateTime(zone)
    val day = if (at.date == now.toLocalDateTime(zone).date) stringResource(Res.string.common_today) else shortDate(now, zone)
    return stringResource(Res.string.import_day_at_time, day, at.clock(is24Hour))
}

private fun LocalDateTime.clock(is24Hour: Boolean): String {
    val minutes = minute.toString().padStart(2, '0')
    if (is24Hour) return "${hour.toString().padStart(2, '0')}:$minutes"
    return "${(hour % 12).let { if (it == 0) 12 else it }}:$minutes ${if (hour < 12) "AM" else "PM"}"
}
