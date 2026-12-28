package dev.juanrincon.opensimmer.profile.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in user's household and its shared preferences as last synced, so Household settings
 * opens offline. A single row (id 0); wiped with the rest of the database on sign-out.
 */
@Entity(tableName = "household")
internal data class HouseholdEntity(
    @PrimaryKey val id: Int = 0,
    @ColumnInfo(name = "household_id") val householdId: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    val name: String,
    @ColumnInfo(name = "group_name") val groupName: String,
    @ColumnInfo(name = "member_count") val memberCount: Int,
    @ColumnInfo(name = "private_household") val privateHousehold: Boolean,
    @ColumnInfo(name = "show_announcements") val showAnnouncements: Boolean,
    @ColumnInfo(name = "lock_recipe_edits") val lockRecipeEdits: Boolean,
    /** Mealie's numbering: 0 is Sunday. */
    @ColumnInfo(name = "first_day_of_week") val firstDayOfWeek: Int,
    @ColumnInfo(name = "recipe_public") val recipePublic: Boolean,
    @ColumnInfo(name = "recipe_show_nutrition") val recipeShowNutrition: Boolean,
    @ColumnInfo(name = "recipe_show_assets") val recipeShowAssets: Boolean,
    @ColumnInfo(name = "recipe_landscape_view") val recipeLandscapeView: Boolean,
    @ColumnInfo(name = "recipe_disable_comments") val recipeDisableComments: Boolean,
)

@Dao
internal interface HouseholdDao {
    @Upsert
    suspend fun upsert(household: HouseholdEntity)

    @Query("SELECT * FROM household WHERE id = 0")
    fun observe(): Flow<HouseholdEntity?>

    @Query("SELECT * FROM household WHERE id = 0")
    suspend fun get(): HouseholdEntity?
}
