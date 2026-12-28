package dev.juanrincon.opensimmer.profile.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * What only the signed-in user's own account carries, kept apart from `users` because that table
 * is also filled with comment authors and household members, whose rows would overwrite these.
 * A single row (id 0); wiped with the rest of the database on sign-out.
 */
@Entity(tableName = "account")
internal data class AccountEntity(
    @PrimaryKey val id: Int = 0,
    @ColumnInfo(name = "user_id") val userId: String,
    val advanced: Boolean,
    @ColumnInfo(name = "cache_key") val cacheKey: String,
    /** The server's single sign-on provider name, e.g. "Authentik"; blank when it has none. */
    @ColumnInfo(name = "sso_provider") val ssoProvider: String,
)

/** The user's long-lived API tokens, by name and creation date. The token values are never stored. */
@Entity(tableName = "api_tokens")
internal data class ApiTokenEntity(
    @PrimaryKey val id: Int,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Instant?,
)

@Dao
internal interface AccountDao {
    @Query("SELECT * FROM account WHERE id = 0")
    fun observe(): Flow<AccountEntity?>

    @Query("SELECT * FROM api_tokens ORDER BY created_at, id")
    fun observeTokens(): Flow<List<ApiTokenEntity>>

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("SELECT sso_provider FROM account WHERE id = 0")
    suspend fun getSsoProvider(): String?

    /** Records who is signed in, for callers that don't know the server's SSO provider name: keeps the stored one. */
    @Transaction
    suspend fun upsertKeepingProvider(userId: String, advanced: Boolean, cacheKey: String) {
        upsert(
            AccountEntity(
                userId = userId,
                advanced = advanced,
                cacheKey = cacheKey,
                ssoProvider = getSsoProvider().orEmpty(),
            )
        )
    }

    @Query("UPDATE account SET advanced = :advanced WHERE id = 0")
    suspend fun setAdvanced(advanced: Boolean)

    @Upsert
    suspend fun upsertTokens(tokens: List<ApiTokenEntity>)

    @Query("DELETE FROM api_tokens")
    suspend fun clearTokens()

    @Query("DELETE FROM api_tokens WHERE id = :id")
    suspend fun deleteToken(id: Int)

    @Transaction
    suspend fun replaceTokens(tokens: List<ApiTokenEntity>) {
        clearTokens()
        upsertTokens(tokens)
    }
}
