package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.profile.domain.AccountError
import dev.juanrincon.opensimmer.profile.domain.AccountExtras
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileSnapshot
import dev.juanrincon.opensimmer.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeProfileRepository : ProfileRepository {
    private val userFlow = MutableStateFlow<User?>(null)
    private val snapshotFlow = MutableStateFlow<ProfileSnapshot?>(null)
    private val accountFlow = MutableStateFlow<AccountExtras?>(null)

    /** What the next [refresh] returns; null means success. */
    var refreshError: DataError.NetworkError<Unit>? = null
    var refreshCount = 0
        private set

    /** What [refreshAccount] returns; null means success. */
    var refreshAccountError: DataError.NetworkError<Unit>? = null
    var refreshAccountCount = 0
        private set

    /** What every account write returns; null means success. */
    var writeError: AccountError? = null
    var createdToken = "eyJ.token"

    var savedDetails: Triple<String?, String?, String?>? = null
        private set
    var changedPassword: Pair<String, String>? = null
        private set
    var uploadedPhoto: String? = null
        private set
    var deletedTokenId: Int? = null
        private set
    var advancedWrites = mutableListOf<Boolean>()
        private set

    override fun observeUser(): Flow<User?> = userFlow

    override fun observeSnapshot(): Flow<ProfileSnapshot?> = snapshotFlow

    override fun observeAccount(): Flow<AccountExtras?> = accountFlow

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> {
        refreshCount++
        return refreshError?.let { Either.Left(it) } ?: Unit.right()
    }

    override suspend fun refreshAccount(): Either<DataError.NetworkError<Unit>, Unit> {
        refreshAccountCount++
        return refreshAccountError?.let { Either.Left(it) } ?: Unit.right()
    }

    override suspend fun saveDetails(fullName: String?, username: String?, email: String?): Either<AccountError, Unit> =
        write {
            savedDetails = Triple(fullName, username, email)
            userFlow.value = userFlow.value?.let {
                it.copy(
                    fullName = fullName ?: it.fullName,
                    username = username ?: it.username,
                    email = email ?: it.email,
                )
            }
        }

    override suspend fun setAdvanced(enabled: Boolean): Either<AccountError, Unit> = write {
        advancedWrites += enabled
        accountFlow.value = accountFlow.value?.copy(advanced = enabled)
    }

    override suspend fun changePassword(current: String, new: String): Either<AccountError, Unit> =
        write { changedPassword = current to new }

    override suspend fun uploadPhoto(bytes: ByteArray, extension: String): Either<AccountError, Unit> =
        write { uploadedPhoto = extension }

    override suspend fun createToken(name: String): Either<AccountError, String> =
        writeError?.left() ?: createdToken.right()

    override suspend fun deleteToken(id: Int): Either<AccountError, Unit> = write {
        deletedTokenId = id
        accountFlow.value = accountFlow.value?.let { extras -> extras.copy(tokens = extras.tokens.filterNot { it.id == id }) }
    }

    private inline fun write(onSuccess: () -> Unit): Either<AccountError, Unit> =
        writeError?.left() ?: run {
            onSuccess()
            Unit.right()
        }

    fun emitUser(user: User?) {
        userFlow.value = user
    }

    fun emitSnapshot(snapshot: ProfileSnapshot?) {
        snapshotFlow.value = snapshot
    }

    fun emitAccount(account: AccountExtras?) {
        accountFlow.value = account
    }
}
