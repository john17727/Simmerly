package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UserDto(
    val id: String,
    // Null for accounts created through OIDC/LDAP; the app falls back to the email.
    val username: String? = null,
    val admin: Boolean,
    val fullName: String? = null,
    val email: String = "",
    val authMethod: String = "Mealie",
    val group: String = "",
    val household: String = "",
    val canInvite: Boolean = false,
    val canManage: Boolean = false,
    val canManageHousehold: Boolean = false,
    val canOrganize: Boolean = false,
    // Mealie's "Show advanced features" preference.
    val advanced: Boolean = false,
    // Changes whenever the profile photo does; appended to the photo URL so caches refresh.
    val cacheKey: String = "",
    // Only filled for the signed-in user (`/api/users/self`).
    val tokens: List<ApiTokenDto>? = null,
)

/** A long-lived API token as Mealie lists it; the token itself is only returned once, on creation. */
@Serializable
internal data class ApiTokenDto(
    val id: Int,
    val name: String,
    val createdAt: String? = null,
)
