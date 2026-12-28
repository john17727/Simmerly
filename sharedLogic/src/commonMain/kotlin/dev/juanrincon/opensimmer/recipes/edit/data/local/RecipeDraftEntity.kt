package dev.juanrincon.opensimmer.recipes.edit.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert

/**
 * An unsaved edit, kept so it survives the app closing (and offline, until Save can reach the
 * server). [originalJson] is the editor's starting copy and [draftJson] what the user has now, both
 * serialized `EditableRecipe`s: comparing them says what changed. [baseDateUpdated] is the recipe's
 * `dateUpdated` when editing started, for the "changed while you were editing" check.
 */
@Entity(tableName = "recipe_drafts")
internal data class RecipeDraftEntity(
    @PrimaryKey @ColumnInfo(name = "recipe_id") val recipeId: String,
    @ColumnInfo(name = "base_date_updated") val baseDateUpdated: String,
    @ColumnInfo(name = "original_json") val originalJson: String,
    @ColumnInfo(name = "draft_json") val draftJson: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
internal interface RecipeDraftDao {
    @Query("SELECT * FROM recipe_drafts WHERE recipe_id = :recipeId")
    suspend fun get(recipeId: String): RecipeDraftEntity?

    @Upsert
    suspend fun upsert(draft: RecipeDraftEntity)

    @Query("DELETE FROM recipe_drafts WHERE recipe_id = :recipeId")
    suspend fun delete(recipeId: String)

    @Query("SELECT recipe_id FROM recipe_drafts")
    suspend fun recipeIds(): List<String>
}
