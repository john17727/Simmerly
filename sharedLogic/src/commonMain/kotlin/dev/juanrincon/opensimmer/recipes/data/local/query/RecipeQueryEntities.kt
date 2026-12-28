package dev.juanrincon.opensimmer.recipes.data.local.query

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import kotlin.time.Instant

/**
 * The server's answer to one filtered, sorted or cookbook query, in order: the row at [position]
 * is the recipe the server listed there. The recipes themselves live in `recipes`, so a cached
 * query reads exactly like the plain list and works offline.
 */
@Entity(
    tableName = "recipe_query_results",
    primaryKeys = ["query_key", "position"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class RecipeQueryResultEntity(
    @ColumnInfo(name = "query_key") val queryKey: String,
    val position: Int,
    @ColumnInfo(name = "recipe_id", index = true) val recipeId: String,
)

/** Paging state and age of one cached query. */
@Entity(tableName = "recipe_query_meta")
internal data class RecipeQueryMetaEntity(
    @PrimaryKey @ColumnInfo(name = "query_key") val queryKey: String,
    /** The next page to fetch, or null once the last page is stored. */
    @ColumnInfo(name = "next_page") val nextPage: Int?,
    /** How many recipes the server says match. */
    val total: Int,
    /** When the query was last shown, for dropping the least recently used ones. */
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Instant,
)
