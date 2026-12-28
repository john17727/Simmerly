package dev.juanrincon.opensimmer.recipes.presentation.imports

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
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayYearLabel
import dev.juanrincon.opensimmer.offline.domain.formatBytes
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportText
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.kind
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_today
import opensimmer.shared.generated.resources.import_day_at_time
import opensimmer.shared.generated.resources.import_exported_from_mealie
import opensimmer.shared.generated.resources.import_html_or_json_you_copied_from
import opensimmer.shared.generated.resources.import_imported_one_after_another
import opensimmer.shared.generated.resources.import_links
import opensimmer.shared.generated.resources.import_page_code
import opensimmer.shared.generated.resources.import_page_opened_on_this_device
import opensimmer.shared.generated.resources.import_page_saved_from_your_browser
import opensimmer.shared.generated.resources.import_pasted_text
import opensimmer.shared.generated.resources.import_photos
import opensimmer.shared.generated.resources.import_read_together_as_one_recipe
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
internal fun Instant.shortDate(now: Instant = Clock.System.now(), zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val date = toLocalDateTime(zone).date
    return if (date.year == now.toLocalDateTime(zone).date.year) date.monthDayLabel() else date.monthDayYearLabel()
}

/** "Today at 6:42 PM", "Dec 16 at 18:42". */
@Composable
internal fun Instant.dayAndTime(
    is24Hour: Boolean,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
): String {
    val at = toLocalDateTime(zone)
    val day = if (at.date == now.toLocalDateTime(zone).date) stringResource(Res.string.common_today) else shortDate(now, zone)
    return stringResource(Res.string.import_day_at_time, day, at.time.clockLabel(is24Hour))
}
