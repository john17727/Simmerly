package dev.juanrincon.opensimmer.recipes.data.local.recipe.model

import androidx.room3.Embedded
import androidx.room3.Relation
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CommentEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserEntity

internal data class CommentWithRelations(
    @Embedded
    val comment: CommentEntity,
    @Relation(
        parentColumns = ["user_id"],
        entityColumns = ["id"]
    )
    val user: UserEntity
)
