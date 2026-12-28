package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "users")
internal data class UserEntity(
    @PrimaryKey val id: String,
    val username: String,
    val admin: Boolean,
    @ColumnInfo(name = "full_name") val fullName: String,
    @ColumnInfo(defaultValue = "") val email: String = "",
    @ColumnInfo(name = "auth_method", defaultValue = "Mealie") val authMethod: String = "Mealie",
    @ColumnInfo(name = "group_name", defaultValue = "") val groupName: String = "",
    @ColumnInfo(name = "household_name", defaultValue = "") val householdName: String = "",
    @ColumnInfo(name = "can_invite", defaultValue = "0") val canInvite: Boolean = false,
    @ColumnInfo(name = "can_manage", defaultValue = "0") val canManage: Boolean = false,
    @ColumnInfo(name = "can_manage_household", defaultValue = "0") val canManageHousehold: Boolean = false,
    @ColumnInfo(name = "can_organize", defaultValue = "0") val canOrganize: Boolean = false,
)
