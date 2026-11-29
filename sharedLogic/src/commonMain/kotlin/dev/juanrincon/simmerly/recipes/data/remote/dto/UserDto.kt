package dev.juanrincon.simmerly.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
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
)
