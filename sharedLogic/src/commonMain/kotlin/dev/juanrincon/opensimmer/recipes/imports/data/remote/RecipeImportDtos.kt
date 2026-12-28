package dev.juanrincon.opensimmer.recipes.imports.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal data class ImportUrlDto(val url: String, val includeTags: Boolean, val includeCategories: Boolean)

@Serializable
internal data class ImportPageDto(
    val data: String,
    val url: String?,
    val includeTags: Boolean,
    val includeCategories: Boolean,
)

@Serializable
internal data class ImportBulkDto(val imports: List<ImportBulkItemDto>)

@Serializable
internal data class ImportBulkItemDto(
    val url: String,
    val tags: List<ImportOrganizerDto>,
    val categories: List<ImportOrganizerDto>,
)

@Serializable
internal data class ImportOrganizerDto(val id: String, val name: String)

@Serializable
internal data class ImportBulkStartedDto(val reportId: String)

/** `progress` and `error` events carry a message, `done` the new recipe's slug. */
@Serializable
internal data class ImportEventDto(val message: String? = null, val slug: String? = null)

@Serializable
internal data class ImportReportDto(
    val id: String,
    val status: String,
    val timestamp: String? = null,
    val entries: List<ImportReportEntryDto> = emptyList(),
) {
    val inProgress: Boolean get() = status == "in-progress"
}

@Serializable
internal data class ImportReportEntryDto(val success: Boolean = false, val message: String = "")
