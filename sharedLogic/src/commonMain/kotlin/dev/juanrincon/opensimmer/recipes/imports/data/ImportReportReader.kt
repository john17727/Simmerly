package dev.juanrincon.opensimmer.recipes.imports.data

import dev.juanrincon.opensimmer.recipes.imports.data.remote.ImportReportDto
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportResult
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Instant

private const val IMPORTED = "Successfully imported recipe "
private val FAILED = Regex("""^failed to .*?((?:https?://|www\.)\S+)\s*$""", RegexOption.IGNORE_CASE)

/**
 * Mealie writes each result as an English sentence with only a recipe's name or a link in it, so
 * the recipes are found again among the [recent] ones by name.
 */
internal fun ImportReportDto.toDomain(recent: List<ImportedRecipe>): ImportReport {
    val unclaimed = recent.toMutableList()
    return ImportReport(
        id = id,
        startedAt = timestamp?.let(::parseServerTime),
        inProgress = inProgress,
        results = entries.map { entry ->
            val name = entry.message.takeIf { entry.success && it.startsWith(IMPORTED) }?.removePrefix(IMPORTED)?.trim()
            val recipe = name?.let { wanted -> unclaimed.firstOrNull { it.name == wanted } }
            recipe?.let { unclaimed -= it }
            ImportResult(
                success = entry.success,
                name = name,
                url = if (entry.success) null else FAILED.find(entry.message)?.groupValues?.get(1),
                message = entry.message,
                recipe = recipe,
            )
        },
    )
}

/** Mealie leaves the zone out of some timestamps; those are UTC. */
internal fun parseServerTime(text: String): Instant? =
    runCatching { Instant.parse(text) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(text.replace(' ', 'T')).toInstant(TimeZone.UTC) }.getOrNull()
