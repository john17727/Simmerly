package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface UserDao {

    @Upsert
    suspend fun upsertAll(users: List<UserEntity>)

    @Upsert
    suspend fun upsert(user: UserEntity)

    /**
     * Saves users known only by name (comment authors, household members). Mealie's summaries
     * leave out the email, sign-in method and permissions, so an existing row only takes the new
     * name and keeps the rest; otherwise the signed-in user's own row would lose them.
     */
    @Transaction
    suspend fun upsertSummaries(users: List<UserEntity>) {
        upsertAll(
            users.map { user ->
                getById(user.id)?.copy(username = user.username, fullName = user.fullName) ?: user
            }
        )
    }

    /**
     * The signed-in user: the row the `account` table points at, since `users` also holds comment
     * authors and household members. Until that row exists (a session from before it was added),
     * the first user stored, which the initial load saves before anyone else.
     */
    @Query(
        """
        SELECT * FROM users
        WHERE id = (SELECT user_id FROM account WHERE id = 0)
            OR NOT EXISTS (SELECT 1 FROM account WHERE id = 0)
        ORDER BY rowid
        LIMIT 1
        """
    )
    fun observeSelf(): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun getById(id: String): UserEntity?
}
