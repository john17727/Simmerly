package dev.juanrincon.opensimmer.profile.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /api/households/self`: open to every member. */
@Serializable
internal data class HouseholdSelfDto(
    val id: String,
    val name: String,
    val groupId: String,
    /** The group's name. */
    val group: String = "",
    val users: List<HouseholdUserDto>? = null,
    val preferences: HouseholdPreferencesFullDto? = null,
)

/** All Mealie shares about a member with people who can't manage the group. */
@Serializable
internal data class HouseholdUserDto(val id: String, val fullName: String = "")

/**
 * The whole household preferences body. `PUT /api/households/preferences` replaces every field,
 * so the app always sends all of them; the defaults are Mealie's.
 */
@Serializable
internal data class HouseholdPreferencesFullDto(
    val privateHousehold: Boolean = true,
    val showAnnouncements: Boolean = true,
    val lockRecipeEditsFromOtherHouseholds: Boolean = true,
    /** 0 is Sunday. */
    val firstDayOfWeek: Int = 0,
    val recipePublic: Boolean = true,
    val recipeShowNutrition: Boolean = false,
    val recipeShowAssets: Boolean = false,
    val recipeLandscapeView: Boolean = false,
    val recipeDisableComments: Boolean = false,
)

/** `PUT /api/admin/households/{id}`: renames when [name] differs; preferences are left alone. */
@Serializable
internal data class RenameHouseholdDto(val id: String, val groupId: String, val name: String)

/** A member as `GET /api/households/members` reports them (needs "Manage group"). */
@Serializable
internal data class HouseholdMemberDto(
    val id: String,
    val username: String? = null,
    val fullName: String? = null,
    val email: String = "",
    val admin: Boolean = false,
    val canInvite: Boolean = false,
    val canManage: Boolean = false,
    val canManageHousehold: Boolean = false,
    val canOrganize: Boolean = false,
)

/** `PUT /api/households/permissions`: sets all four flags; Mealie refuses the caller's own. */
@Serializable
internal data class SetPermissionsDto(
    val userId: String,
    val canManageHousehold: Boolean,
    val canManage: Boolean,
    val canInvite: Boolean,
    val canOrganize: Boolean,
)
