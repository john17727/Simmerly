package dev.juanrincon.opensimmer.server.domain

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

/** What Server details shows about the signed-in Mealie server, as last fetched. */
@Serializable
data class ServerDetails(
    /** Mealie's version without the leading "v". */
    val version: String,
    val passwordLogin: Boolean,
    /** The single sign-on provider's name; null when the server offers none. */
    val ssoName: String?,
    val allowSignup: Boolean,
    /** How long a sign-in lasts before it must be renewed; null when unknown. */
    val tokenHours: Int?,
    /** Null for members: only admins can read the rest. */
    val admin: AdminDetails?,
)

/** The admin-only part: health checks, counts and maintenance summaries. */
@Serializable
data class AdminDetails(
    /** Without the leading "v"; null when Mealie couldn't tell. */
    val latestVersion: String?,
    val upToDate: Boolean,
    val emailReady: Boolean,
    val baseUrlSet: Boolean,
    /** Null when single sign-on is off on this server. */
    val ssoReady: Boolean?,
    val people: Int?,
    val households: Int?,
    val groups: Int?,
    /** As Mealie names it, e.g. "postgres" or "sqlite". */
    val database: String?,
    val defaultGroup: String?,
    val defaultHousehold: String?,
    val buildId: String?,
    val scraperVersion: String?,
    /** Mealie's own wording, e.g. "1.2 GB". */
    val storageUsed: String?,
    val unusedImages: Int?,
    val backupCount: Int?,
    /** In the server's local time, which is all Mealie gives. */
    val newestBackup: LocalDateTime?,
) {
    val updateAvailable: Boolean get() = !upToDate && latestVersion != null
}
