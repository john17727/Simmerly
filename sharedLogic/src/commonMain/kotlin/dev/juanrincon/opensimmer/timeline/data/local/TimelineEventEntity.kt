package dev.juanrincon.opensimmer.timeline.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserEntity
import kotlin.time.Instant

/** No foreign key to `recipes`/`users`: a list refresh clears `recipes`, which must not wipe this. */
@Entity(
    tableName = "timeline_events",
    indices = [Index("recipe_id")],
)
internal data class TimelineEventEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    val subject: String,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "event_message") val eventMessage: String?,
    @ColumnInfo(name = "has_image") val hasImage: Boolean,
    val timestamp: Instant,
)

internal data class TimelineEventWithUser(
    @Embedded val event: TimelineEventEntity,
    @Relation(parentColumns = ["user_id"], entityColumns = ["id"])
    val user: UserEntity?,
)
