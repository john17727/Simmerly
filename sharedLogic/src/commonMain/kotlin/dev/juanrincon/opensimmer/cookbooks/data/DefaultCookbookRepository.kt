package dev.juanrincon.opensimmer.cookbooks.data

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.cookbooks.data.local.CookbookEntity
import dev.juanrincon.opensimmer.cookbooks.data.remote.CookbookNetworkClient
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookInDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookUpdateDto
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookRepository
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.CacheTtl
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.optimistic
import dev.juanrincon.opensimmer.core.data.remote.RecipeImageSize
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.data.query.RecipeQueryFilter
import dev.juanrincon.opensimmer.recipes.data.remote.dto.QueryFilterDto
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.data.local.recipe.observeImageKeys
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

internal class DefaultCookbookRepository(
    private val networkClient: CookbookNetworkClient,
    private val database: OpenSimmerDatabase,
    private val sessionDataStore: SessionDataStore,
    private val userRepository: UserRepository,
    private val freshness: Freshness,
) : CookbookRepository {
    private val dao = database.cookbookDao()

    private val refreshMutex = Mutex()

    /**
     * Deletes that can still be undone. Only in memory: after a restart nothing offers the Undo any
     * more, so a cookbook still marked as deleted is one the server has to be told about.
     */
    private val undoable = MutableStateFlow(emptySet<String>())

    /** Deleted on the server from here, so a list fetched just before can't bring them back. */
    private val deletedHere = MutableStateFlow(emptySet<String>())

    private val userIdFlow: Flow<String?> = flow { emit(userRepository.currentUserId().getOrNull()) }

    override fun observeCookbooks(): Flow<List<Cookbook>> = combine(
        dao.observeAll(),
        sessionDataStore.observeServerAddress(),
        userIdFlow,
        database.recipeDao().observeImageKeys(),
    ) { cookbooks, host, userId, imageKeys -> cookbooks.map { it.toDomain(host, userId, imageKeys) } }

    override fun observeCookbook(id: String): Flow<Cookbook?> = combine(
        dao.observe(id),
        sessionDataStore.observeServerAddress(),
        userIdFlow,
        database.recipeDao().observeImageKeys(),
    ) { cookbook, host, userId, imageKeys -> cookbook?.toDomain(host, userId, imageKeys) }

    override suspend fun refresh(force: Boolean): Either<CookbookError, Unit> =
        refreshMutex.withLock { sync(force) }

    private suspend fun sync(force: Boolean): Either<CookbookError, Unit> = either {
        val unsent = dao.getAll().filter { it.pendingDelete && it.id !in undoable.value }.map { it.id }
        if (!force && unsent.isEmpty() && !freshness.isStale(CacheKeys.COOKBOOKS, CacheTtl.COOKBOOKS)) return@either
        // Offline they stay hidden for the next refresh; the list request below fails as well.
        val refused = unsent.filter { deleteOnServer(it).isLeft() }.toSet()
        val remote = networkClient.getAll().mapLeft { CookbookError.Network }.bind().items
        // Without the user's household nothing can be told apart as theirs, so this fails the
        // refresh rather than showing every cookbook as read-only.
        val myHousehold = networkClient.getSelfHousehold().mapLeft { CookbookError.Network }.bind().id
        // Covers are fetched together; one that fails keeps its last count and photos.
        val covers = coroutineScope {
            remote.map { cookbook ->
                async { cookbook.id to networkClient.getCover(cookbook.id).getOrNull() }
            }.awaitAll().toMap()
        }
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                // Read here, not before the requests: one may have been deleted or undone meanwhile.
                val existing = dao.getAll().associateBy { it.id }
                val rows = remote.filter { it.id !in deletedHere.value }.map { dto ->
                    val old = existing[dto.id]
                    val cover = covers[dto.id]
                    dto.toEntity(
                        isMine = dto.householdId == myHousehold,
                        total = cover?.total ?: old?.total,
                        coverIds = cover?.items?.joinToString(",") { it.id } ?: old?.coverRecipeIds.orEmpty(),
                        isNew = old?.isNew ?: false,
                        // The server answered but kept it: show it again rather than hide it forever.
                        pendingDelete = old?.pendingDelete == true && dto.id !in refused,
                    )
                }
                dao.deleteAllExcept(rows.map { it.id })
                dao.upsertAll(rows)
            }
        }
        freshness.markSynced(CacheKeys.COOKBOOKS)
    }

    override suspend fun create(
        name: String,
        description: String,
        filters: RecipeFilters,
        public: Boolean,
    ): Either<CookbookError, Cookbook> = either {
        val userId = userRepository.currentUserId().getOrNull()
        val position = (dao.getAll().filter { it.isMine }.maxOfOrNull { it.position } ?: 0) + 1
        val body = CookbookInDto(
            name = name,
            description = description,
            position = position,
            public = public,
            queryFilterString = savedFilterString(filters, userId),
        )
        val created = networkClient.create(body).mapLeft { CookbookError.Network }.bind()
        insertNew(created, userId)
    }

    override suspend fun update(
        id: String,
        name: String,
        description: String,
        public: Boolean,
        filters: RecipeFilters?,
    ): Either<CookbookError, Unit> = either {
        val current = ensureNotNull(dao.get(id)) { CookbookError.NotFound }
        ensure(current.isMine) { CookbookError.NotEditable }
        val userId = userRepository.currentUserId().getOrNull()
        val filterString = filters?.let { savedFilterString(it, userId) } ?: current.queryFilterString
        val body = CookbookInDto(name, description, current.position, public, filterString)
        optimistic(
            apply = { dao.upsert(current.copy(name = name, description = description, public = public)) },
            remote = { networkClient.update(id, body) },
            rollback = { dao.upsert(current) },
            // The server parses the new filter; its count and photos change with it.
            onSuccess = { updated ->
                dao.upsert(
                    updated.toEntity(
                        isMine = true,
                        total = current.total,
                        coverIds = current.coverRecipeIds,
                        isNew = current.isNew,
                        pendingDelete = false,
                    )
                )
                if (filters != null) refreshCover(id)
            },
            mapError = { CookbookError.Network },
        ).map { }.bind()
    }

    override suspend fun markDeleted(id: String) {
        undoable.update { it + id }
        dao.setPendingDelete(id, true)
    }

    override suspend fun undoDelete(id: String) {
        dao.setPendingDelete(id, false)
        endUndo(id)
    }

    override fun endUndo(id: String) = undoable.update { it - id }

    override suspend fun commitDelete(id: String): Either<CookbookError, Unit> = either {
        val current = ensureNotNull(dao.get(id)) { CookbookError.NotFound }
        ensure(current.isMine) { CookbookError.NotEditable }
        deleteOnServer(id).onLeft {
            // A refresh may have deleted it first, and then the server no longer knows it.
            if (id in deletedHere.value) return@either
            dao.setPendingDelete(id, false)
        }.bind()
    }

    private suspend fun deleteOnServer(id: String): Either<CookbookError, Unit> =
        networkClient.delete(id).mapLeft { CookbookError.Network }.map {
            deletedHere.update { it + id }
            dao.delete(id)
        }

    override suspend fun reorder(orderedIds: List<String>): Either<CookbookError, Unit> = either {
        val mine = dao.getAll().filter { it.isMine }.associateBy { it.id }
        val ordered = orderedIds.mapNotNull { mine[it] }
        ensure(ordered.size == orderedIds.size) { CookbookError.NotEditable }
        val body = ordered.mapIndexed { index, cookbook -> cookbook.toUpdateDto(position = index + 1) }
        optimistic(
            apply = { ordered.forEachIndexed { index, cookbook -> dao.setPosition(cookbook.id, index + 1) } },
            remote = { networkClient.updateMany(body) },
            rollback = { ordered.forEach { dao.setPosition(it.id, it.position) } },
            mapError = { CookbookError.Network },
        ).map { }.bind()
    }

    override suspend fun copy(id: String): Either<CookbookError, Cookbook> = either {
        val source = ensureNotNull(dao.get(id)) { CookbookError.NotFound }
        val userId = userRepository.currentUserId().getOrNull()
        val position = (dao.getAll().filter { it.isMine }.maxOfOrNull { it.position } ?: 0) + 1
        val body = CookbookInDto(
            name = source.name,
            description = source.description,
            position = position,
            public = false,
            queryFilterString = source.queryFilterString,
        )
        val created = networkClient.create(body).mapLeft { CookbookError.Network }.bind()
        insertNew(created, userId)
    }

    override suspend fun markSeen(id: String) = dao.markSeen(id)

    override suspend fun mealieCookbooksUrl(): Either<CookbookError, String> = either {
        val host = ensureNotNull(sessionDataStore.getServerAddress()) { CookbookError.Network }
        val group = networkClient.getSelfGroup().mapLeft { CookbookError.Network }.bind()
        "${host.trimEnd('/')}/g/${group.slug}/cookbooks"
    }

    private suspend fun insertNew(created: CookbookDto, userId: String?): Cookbook {
        val entity = created.toEntity(isMine = true, total = null, coverIds = "", isNew = true, pendingDelete = false)
        dao.upsert(entity)
        refreshCover(created.id)
        val stored = dao.get(created.id) ?: entity
        return stored.toDomain(sessionDataStore.getServerAddress(), userId)
    }

    private suspend fun refreshCover(id: String) {
        networkClient.getCover(id).onRight { cover ->
            dao.setCover(id, cover.total, cover.items.joinToString(",") { it.id })
        }
    }

    /** A saved cookbook's "not made lately" uses Mealie's relative date so it keeps moving. */
    private fun savedFilterString(filters: RecipeFilters, userId: String?): String =
        RecipeQueryFilter.build(filters, userId, RecipeQueryFilter.RELATIVE_MONTH_AGO).orEmpty()

    private fun CookbookDto.toEntity(
        isMine: Boolean,
        total: Int?,
        coverIds: String,
        isNew: Boolean,
        pendingDelete: Boolean,
    ) = CookbookEntity(
        id = id,
        slug = slug.orEmpty(),
        name = name,
        description = description,
        queryFilterString = queryFilterString,
        queryFilterJson = cookbookJson.encodeToString(QueryFilterDto.serializer(), queryFilter),
        public = public,
        position = position,
        groupId = groupId,
        householdId = householdId,
        householdName = household?.name.orEmpty(),
        isMine = isMine,
        total = total,
        coverRecipeIds = coverIds,
        isNew = isNew,
        pendingDelete = pendingDelete,
    )

    private fun CookbookEntity.toUpdateDto(position: Int) = CookbookUpdateDto(
        id = id,
        groupId = groupId,
        householdId = householdId,
        name = name,
        description = description,
        slug = slug,
        position = position,
        public = public,
        queryFilterString = queryFilterString,
    )
}

internal val cookbookJson = Json { ignoreUnknownKeys = true }

/** Reads a stored cookbook's filter; null when the Filters sheet can't express it. */
internal fun CookbookEntity.parsedFilters(userId: String?): RecipeFilters? {
    val parts = runCatching {
        cookbookJson.decodeFromString(QueryFilterDto.serializer(), queryFilterJson).parts
    }.getOrNull() ?: return null
    // A non-empty string that parsed to no parts is something Mealie understood and we don't.
    if (parts.isEmpty() && queryFilterString.isNotBlank()) return null
    return RecipeQueryFilter.parse(parts, userId)
}

internal fun CookbookEntity.toDomain(
    host: String?,
    userId: String?,
    imageKeys: Map<String, String> = emptyMap(),
) = Cookbook(
    id = id,
    slug = slug,
    name = name,
    description = description,
    public = public,
    position = position,
    householdId = householdId,
    householdName = householdName,
    isMine = isMine,
    filters = parsedFilters(userId),
    total = total,
    coverImages = coverRecipeIds.split(',').filter { it.isNotBlank() }
        .map { recipeImageUrl(host, it, imageKeys[it], RecipeImageSize.Thumbnail) },
    isNew = isNew,
)
