package dev.juanrincon.simmerly.recipes.edit.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.simmerly.recipes.domain.LoadingResult
import dev.juanrincon.simmerly.recipes.domain.RecipeRepository
import dev.juanrincon.simmerly.recipes.domain.model.RecipeDetail
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerRepository
import dev.juanrincon.simmerly.recipes.edit.data.local.RecipeDraftEntity
import dev.juanrincon.simmerly.recipes.edit.data.remote.ParsedRefDto
import dev.juanrincon.simmerly.recipes.edit.data.remote.PutRecipeError
import dev.juanrincon.simmerly.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.ParsedLine
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.domain.formatQuantity
import dev.juanrincon.simmerly.recipes.edit.domain.newEditKey
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.domain.withOrganizers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

internal class DefaultRecipeEditRepository(
    private val client: RecipeEditNetworkClient,
    database: SimmerlyDatabase,
    private val recipes: RecipeRepository,
    private val organizerRepository: OrganizerRepository,
    private val photos: DraftPhotoStore,
    private val offlinePhotos: OfflinePhotoStore,
    private val clock: Clock = Clock.System,
) : RecipeEditRepository {
    private val drafts = database.recipeDraftDao()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    override suspend fun open(recipeId: String): Either<RecipeEditError, EditSession> {
        val cached = cachedRecipe(recipeId)
        drafts.get(recipeId)?.let { row ->
            val original = runCatching { json.decodeFromString(EditableRecipe.serializer(), row.originalJson) }.getOrNull()
            val draft = runCatching { json.decodeFromString(EditableRecipe.serializer(), row.draftJson) }.getOrNull()
            if (original != null && draft != null) {
                return EditSession(
                    recipeId = recipeId,
                    original = original,
                    draft = draft.withCurrentPhotoPath(),
                    baseDateUpdated = row.baseDateUpdated,
                    photoUrl = cached?.image?.takeIf { it.isNotBlank() },
                    resumed = original != draft,
                    offline = false,
                ).right()
            }
            drafts.delete(recipeId)
        }
        val remote = client.getRecipeJson(recipeId)
        val fromServer = remote.getOrNull()?.let { body ->
            runCatching { json.decodeFromJsonElement(RecipeDetailDto.serializer(), body) }.getOrNull()
        }
        if (fromServer != null) {
            val editable = fromServer.toEditable()
            return EditSession(
                recipeId = recipeId,
                original = editable,
                draft = editable,
                baseDateUpdated = fromServer.dateUpdated,
                photoUrl = cached?.image?.takeIf { it.isNotBlank() },
                resumed = false,
                offline = false,
            ).right()
        }
        // Offline (or a body the app can't read): start from the cache.
        if (cached == null) {
            return (if (remote.leftOrNull()?.isOffline() == true) RecipeEditError.Offline else RecipeEditError.NotFound).left()
        }
        val editable = cached.toEditable()
        return EditSession(
            recipeId = recipeId,
            original = editable,
            draft = editable,
            baseDateUpdated = cached.dateUpdated.toString(),
            photoUrl = cached.image.takeIf { it.isNotBlank() },
            resumed = false,
            offline = remote.isLeft(),
        ).right()
    }

    private fun EditableRecipe.withCurrentPhotoPath(): EditableRecipe = when (val photo = photo) {
        is PhotoEdit.File -> copy(photo = photo.copy(path = photos.currentPath(photo.path)))
        else -> this
    }

    private suspend fun cachedRecipe(recipeId: String): RecipeDetail? =
        recipes.recipeDetails(recipeId)
            .first { it.isLeft() || it.getOrNull() is LoadingResult.Loaded }
            .getOrNull()
            ?.let { (it as? LoadingResult.Loaded)?.data }

    override suspend fun saveDraft(session: EditSession, draft: EditableRecipe) {
        drafts.upsert(
            RecipeDraftEntity(
                recipeId = session.recipeId,
                baseDateUpdated = session.baseDateUpdated,
                originalJson = json.encodeToString(EditableRecipe.serializer(), session.original),
                draftJson = json.encodeToString(EditableRecipe.serializer(), draft),
                updatedAt = clock.now().toEpochMilliseconds(),
            )
        )
    }

    override suspend fun storePhoto(recipeId: String, bytes: ByteArray, extension: String): PhotoEdit.File =
        PhotoEdit.File(path = photos.write(recipeId, bytes, extension), extension = extension)

    override suspend fun discard(recipeId: String) {
        drafts.delete(recipeId)
        photos.delete(recipeId)
    }

    override suspend fun save(session: EditSession, draft: EditableRecipe, force: Boolean): Either<RecipeEditError, String> = either {
        val server = client.getRecipeJson(session.recipeId).mapLeft { it.toEditError() }.bind()
        ensure(
            !(!force && !sameInstant(
                server.dateUpdated,
                session.baseDateUpdated
            ))
        ) { RecipeEditError.Conflict(server.dateUpdated?.toInstantOrNull()) }
        // New foods, units and organizers are made first. The draft is kept with their ids so a
        // failed save doesn't make them twice.
        val resolved = createPending(draft).bind()
        if (resolved != draft) saveDraft(session, resolved)

        val slug = server.slug ?: raise(RecipeEditError.Failed)
        val body = mergeRecipeJson(server, session.original, resolved)
        val saved = client.putRecipe(slug, body).mapLeft {
            when (it) {
                PutRecipeError.Forbidden -> RecipeEditError.Forbidden
                is PutRecipeError.Network -> it.error.toEditError()
                is PutRecipeError.Rejected -> RecipeEditError.Failed
            }
        }.bind()

        // The fields are saved. Should the photo fail, a retry only needs to redo the photo.
        val newSlug = saved.slug ?: slug
        val newBase = saved.dateUpdated ?: session.baseDateUpdated
        saveDraft(session.copy(original = resolved.copy(photo = PhotoEdit.Keep), baseDateUpdated = newBase), resolved)
        when (val photo = resolved.photo) {
            PhotoEdit.Keep -> Unit
            is PhotoEdit.File -> {
                val bytes = photos.read(photo.path) ?: raise(RecipeEditError.Failed)
                client.uploadImage(newSlug, bytes, photo.extension).mapLeft { it.toEditError() }.bind()
            }
            is PhotoEdit.Url -> client.imageFromUrl(newSlug, photo.url).mapLeft { it.toEditError() }.bind()
            PhotoEdit.Remove -> client.deleteImage(newSlug).mapLeft { it.toEditError() }.bind()
        }
        discard(session.recipeId)
        // The copy saved for offline use is the old photo; the next offline sync gets the new one.
        if (resolved.photo != PhotoEdit.Keep) offlinePhotos.delete(listOf(session.recipeId))
        recipes.refreshRecipe(session.recipeId)
        // A photo change bumps the recipe again; read the latest so a later save isn't a conflict.
        if (resolved.photo == PhotoEdit.Keep) newBase
        else client.getRecipeJson(session.recipeId).getOrNull()?.dateUpdated ?: newBase
    }

    /** Creates every organizer, unit and food without an id, each name once. */
    private suspend fun createPending(draft: EditableRecipe): Either<RecipeEditError, EditableRecipe> = either {
        var result = draft
        for (kind in OrganizerKind.entries) {
            val list = result.organizers(kind)
            if (list.none { it.id == null }) continue
            val path = when (kind) {
                OrganizerKind.Categories -> "categories"
                OrganizerKind.Tags -> "tags"
                OrganizerKind.Tools -> "tools"
            }
            val made = list.map { o ->
                if (o.id != null) o
                else client.createOrganizer(path, o.name.trim()).map { EditOrganizer(it.id, it.name) }
                    .mapLeft { it.toEditError() }.bind()
            }
            result = result.withOrganizers(kind, made)
        }

        val units = mutableMapOf<String, EditUnit>()
        val foods = mutableMapOf<String, EditFood>()
        val ingredients = result.ingredients.map { row ->
            if (row !is EditIngredient.Item) return@map row
            val unit = row.unit?.let { u ->
                if (u.id != null) u
                else units.getOrPut(u.name.trim().lowercase()) {
                    client.createUnit(u.name.trim()).mapLeft { it.toEditError() }.bind().let { dto ->
                        EditUnit(dto.id, dto.name, dto.pluralName, dto.abbreviation, dto.pluralAbbreviation, dto.useAbbreviation)
                    }
                }
            }
            val food = row.food?.let { f ->
                if (f.id != null) f
                else foods.getOrPut(f.name.trim().lowercase()) {
                    client.createFood(f.name.trim()).mapLeft { it.toEditError() }.bind().let { dto ->
                        EditFood(dto.id, dto.name, dto.pluralName)
                    }
                }
            }
            row.copy(unit = unit, food = food)
        }
        result.copy(ingredients = ingredients)
    }

    override suspend fun refreshRecipe(recipeId: String) {
        recipes.refreshRecipe(recipeId)
    }

    override suspend fun isOnline(): Boolean = client.ping().isRight()

    override suspend fun parseIngredients(lines: List<String>): Either<RecipeEditError, List<ParsedLine>> =
        client.parseIngredients(lines).mapLeft { it.toEditError() }.map { parsed ->
            parsed.mapIndexed { i, p ->
                val input = p.input ?: lines.getOrElse(i) { "" }
                val parts = p.ingredient
                ParsedLine(
                    input = input,
                    item = EditIngredient.Item(
                        key = newEditKey(),
                        quantity = formatQuantity(parts.quantity),
                        unit = parts.unit?.toEditUnit(),
                        food = parts.food?.let { EditFood(it.id, it.name, it.pluralName) },
                        note = parts.note.orEmpty(),
                        raw = input,
                    ),
                    confidence = p.confidence.average,
                    newFood = parts.food != null && parts.food.id == null,
                )
            }
        }

    override suspend fun searchFoods(query: String): Either<RecipeEditError, List<EditFood>> =
        client.searchFoods(query, perPage = FOOD_RESULTS).mapLeft { it.toEditError() }
            .map { page -> page.items.map { EditFood(it.id, it.name, it.pluralName) } }

    override suspend fun units(): Either<RecipeEditError, List<EditUnit>> =
        client.getUnits().mapLeft { it.toEditError() }.map { page ->
            page.items.map {
                EditUnit(it.id, it.name, it.pluralName, it.abbreviation, it.pluralAbbreviation, it.useAbbreviation)
            }
        }

    override fun organizers(kind: OrganizerKind): Flow<List<EditOrganizer>> = when (kind) {
        OrganizerKind.Categories -> organizerRepository.observeCategories()
        OrganizerKind.Tags -> organizerRepository.observeTags()
        OrganizerKind.Tools -> organizerRepository.observeTools()
    }.map { list -> list.map { EditOrganizer(it.id, it.name) }.sortedBy { it.name.lowercase() } }

    private companion object {
        const val FOOD_RESULTS = 50
    }
}

private fun ParsedRefDto.toEditUnit() = EditUnit(
    id = id,
    name = name,
    pluralName = pluralName,
    abbreviation = abbreviation.orEmpty(),
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation ?: false,
)

internal fun DataError.NetworkError<Unit>.isOffline(): Boolean = when (this) {
    DataError.NetworkError.NoInternet,
    DataError.NetworkError.UnresolvedAddress,
    DataError.NetworkError.RequestTimeout -> true
    else -> false
}

private fun DataError.NetworkError<Unit>.toEditError(): RecipeEditError =
    if (isOffline()) RecipeEditError.Offline else RecipeEditError.Failed

private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(this) }.getOrNull()

/** Both timestamps name the same moment, however each is written. */
internal fun sameInstant(a: String?, b: String?): Boolean {
    if (a == null || b == null) return a == b
    val ia = a.toInstantOrNull()
    val ib = b.toInstantOrNull()
    return if (ia != null && ib != null) ia == ib else a == b
}
