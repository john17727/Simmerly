package dev.juanrincon.opensimmer.recipes.domain.model

data class User(
    val id: String,
    val username: String,
    val admin: Boolean,
    val fullName: String,
    val image: String,
    val email: String = "",
    val authMethod: String = "Mealie",
    val groupName: String = "",
    val householdName: String = "",
    val permissions: UserPermissions = UserPermissions(),
)

/** What the signed-in user may do on the server; drives which Profile rows are shown. */
data class UserPermissions(
    val canInvite: Boolean = false,
    val canManage: Boolean = false,
    val canManageHousehold: Boolean = false,
    val canOrganize: Boolean = false,
)
