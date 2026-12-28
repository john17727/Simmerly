package dev.juanrincon.opensimmer.server.data.remote

import kotlinx.serialization.Serializable

/** `GET /api/app/about`: the part Server details shows. */
@Serializable
internal data class ServerAboutDto(
    val version: String,
    val allowSignup: Boolean = false,
    val allowPasswordLogin: Boolean = true,
    val enableOidc: Boolean = false,
    val oidcProviderName: String = "",
    /** Hours a sign-in lasts. */
    val tokenTime: Int? = null,
)

/** `GET /api/admin/about`; admin only. */
@Serializable
internal data class ServerAdminAboutDto(
    val versionLatest: String = "",
    val dbType: String = "",
    val defaultGroup: String = "",
    val defaultHousehold: String = "",
    val buildId: String = "",
    val recipeScraperVersion: String = "",
)

/** `GET /api/admin/about/check`; admin only. */
@Serializable
internal data class ServerCheckDto(
    val emailReady: Boolean = false,
    val oidcReady: Boolean = false,
    val baseUrlSet: Boolean = false,
    val isUpToDate: Boolean = true,
)

/** `GET /api/admin/about/statistics`; admin only. */
@Serializable
internal data class ServerStatisticsDto(
    val totalUsers: Int? = null,
    val totalHouseholds: Int? = null,
    val totalGroups: Int? = null,
)

/** `GET /api/admin/maintenance`; admin only. */
@Serializable
internal data class MaintenanceSummaryDto(
    val dataDirSize: String = "",
    val cleanableImages: Int = 0,
    val cleanableDirs: Int = 0,
)

/** `GET /api/admin/backups`; admin only. */
@Serializable
internal data class AllBackupsDto(val imports: List<BackupFileDto> = emptyList())

@Serializable
internal data class BackupFileDto(val name: String, val date: String, val size: String)

@Serializable
internal data class EmailTestDto(val email: String)

/** `POST /api/admin/email`: Mealie answers 200 either way; [success] says how it went. */
@Serializable
internal data class EmailSuccessDto(val success: Boolean, val error: String? = null)

@Serializable
internal data class MaintenanceStorageDto(
    val tempDirSize: String? = null,
    val backupsDirSize: String? = null,
    val groupsDirSize: String? = null,
    val recipesDirSize: String? = null,
    val userDirSize: String? = null,
)

@Serializable
internal data class FileTokenDto(val fileToken: String)
