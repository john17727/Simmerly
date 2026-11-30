package dev.juanrincon.simmerly.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.right
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.domain.ProfileSnapshot
import dev.juanrincon.simmerly.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeProfileRepository : ProfileRepository {
    private val userFlow = MutableStateFlow<User?>(null)
    private val snapshotFlow = MutableStateFlow<ProfileSnapshot?>(null)

    /** What the next [refresh] returns; null means success. */
    var refreshError: DataError.NetworkError<Unit>? = null
    var refreshCount = 0
        private set

    override fun observeUser(): Flow<User?> = userFlow

    override fun observeSnapshot(): Flow<ProfileSnapshot?> = snapshotFlow

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> {
        refreshCount++
        return refreshError?.let { Either.Left(it) } ?: Unit.right()
    }

    fun emitUser(user: User?) {
        userFlow.value = user
    }

    fun emitSnapshot(snapshot: ProfileSnapshot?) {
        snapshotFlow.value = snapshot
    }
}
