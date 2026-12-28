package dev.juanrincon.opensimmer.profile.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in user's group as last synced, so Group settings opens offline. A single row (id 0);
 * wiped with the rest of the database on sign-out. Provider details aren't kept: they're only shown
 * online.
 */
@Entity(tableName = "group_settings")
internal data class GroupSettingsEntity(
    @PrimaryKey val id: Int = 0,
    @ColumnInfo(name = "group_id") val groupId: String,
    val name: String,
    @ColumnInfo(name = "household_count") val householdCount: Int?,
    @ColumnInfo(name = "member_count") val memberCount: Int?,
    @ColumnInfo(name = "private_group") val privateGroup: Boolean,
    @ColumnInfo(name = "show_announcements") val showAnnouncements: Boolean,
    /** False on servers without AI providers. */
    @ColumnInfo(name = "ai_supported") val aiSupported: Boolean,
    @ColumnInfo(name = "default_provider_id") val defaultProviderId: String?,
    @ColumnInfo(name = "image_provider_id") val imageProviderId: String?,
    @ColumnInfo(name = "audio_provider_id") val audioProviderId: String?,
    @ColumnInfo(name = "enrich_non_ai_imports") val enrichNonAiImports: Boolean,
    /** [dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSummaryDto] list as JSON. */
    @ColumnInfo(name = "providers_json") val providersJson: String,
)

@Dao
internal interface GroupSettingsDao {
    @Upsert
    suspend fun upsert(group: GroupSettingsEntity)

    @Query("SELECT * FROM group_settings WHERE id = 0")
    fun observe(): Flow<GroupSettingsEntity?>

    @Query("SELECT * FROM group_settings WHERE id = 0")
    suspend fun get(): GroupSettingsEntity?
}
