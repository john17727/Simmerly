package dev.juanrincon.simmerly.recipes.edit.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.data.remote.dto.FoodDto
import dev.juanrincon.simmerly.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.simmerly.recipes.data.remote.dto.SubstitutionDto
import dev.juanrincon.simmerly.recipes.domain.LoadingResult
import dev.juanrincon.simmerly.recipes.domain.RecipeRepository
import dev.juanrincon.simmerly.recipes.domain.model.RecipeDetail
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerRepository
import dev.juanrincon.simmerly.recipes.edit.data.local.RecipeDraftEntity
import dev.juanrincon.simmerly.recipes.edit.data.remote.ParsedIngredientDto
import dev.juanrincon.simmerly.recipes.edit.data.remote.ParsedRefDto
import dev.juanrincon.simmerly.recipes.edit.data.remote.PutRecipeError
import dev.juanrincon.simmerly.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.EditSubstitution
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.FoodBook
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReading
import dev.juanrincon.simmerly.recipes.edit.domain.KnownFood
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.ParsedLine
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.ReadLine
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.domain.SavedRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.formatQuantity
import dev.juanrincon.simmerly.recipes.edit.domain.newEditKey
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.domain.withOrganizers
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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

    override suspend fun save(session: EditSession, draft: EditableRecipe, force: Boolean): Either<RecipeEditError, SavedRecipe> = either {
        // Whatever happens next, the stored draft is what was being saved.
        saveDraft(session, draft)
        val server = client.getRecipeJson(session.recipeId).mapLeft { it.toEditError() }.bind()
        ensure(
            !(!force && !sameInstant(
                server.dateUpdated,
                session.baseDateUpdated
            ))
        ) { RecipeEditError.Conflict(server.dateUpdated?.toInstantOrNull()) }
        // New foods, units and organizers are made first. The draft is kept with their ids so a
        // failed save doesn't make them twice.
        val resolved = createPending(draft) { saveDraft(session, it) }.bind()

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
        val aliasesSaved = saveAliases(resolved)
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
        val base = if (resolved.photo == PhotoEdit.Keep) newBase
        else client.getRecipeJson(session.recipeId).getOrNull()?.dateUpdated ?: newBase
        SavedRecipe(base, aliasesSaved)
    }

    /**
     * Teaches the server the other names picked for foods the recipe still uses. The recipe is
     * saved by now, so a name that can't be added is reported rather than failing the save.
     */
    private suspend fun saveAliases(draft: EditableRecipe): Boolean {
        val used = draft.items.mapNotNull { it.food?.id }.toSet()
        var allSaved = true
        draft.foodAliases.filter { it.foodId in used }.groupBy({ it.foodId }, { it.name.trim() }).forEach { [foodId, names] ->
            val saved = client.getFoodJson(foodId).flatMap { food ->
                val aliases = (food["aliases"] as? JsonArray).orEmpty()
                val known = aliases.map { (it as? JsonObject)?.get("name") } + food["name"] + food["pluralName"]
                val knownNames = known.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() }
                val added = names.distinctBy { it.lowercase() }.filter { it.lowercase() !in knownNames }
                if (added.isEmpty()) Unit.right()
                else client.putFood(foodId, JsonObject(food + ("aliases" to JsonArray(aliases + added.map { JsonObject(mapOf("name" to JsonPrimitive(it))) }))))
            }
            if (saved.isLeft()) allSaved = false
        }
        return allSaved
    }

    /**
     * Creates every organizer, unit and food without an id, each name once. [keep] gets the draft
     * after each, so whatever fails next, the ones already made aren't made again.
     */
    private suspend fun createPending(
        draft: EditableRecipe,
        keep: suspend (EditableRecipe) -> Unit,
    ): Either<RecipeEditError, EditableRecipe> = either {
        var result = draft
        suspend fun update(next: EditableRecipe) {
            result = next
            keep(next)
        }
        for (kind in OrganizerKind.entries) {
            val path = when (kind) {
                OrganizerKind.Categories -> "categories"
                OrganizerKind.Tags -> "tags"
                OrganizerKind.Tools -> "tools"
            }
            for (new in result.organizers(kind).filter { it.id == null }) {
                val made = client.createOrganizer(path, new.name.trim()).mapLeft { it.toEditError() }.bind()
                val list = result.organizers(kind).map { if (it == new) EditOrganizer(made.id, made.name) else it }
                update(result.withOrganizers(kind, list))
            }
        }
        for (name in result.items.mapNotNull { it.unit }.filter { it.id == null }.newNames { it.name }) {
            val made = client.createUnit(name).mapLeft { it.toEditError() }.bind().let { dto ->
                EditUnit(dto.id, dto.name, dto.pluralName, dto.abbreviation, dto.pluralAbbreviation, dto.useAbbreviation)
            }
            update(result.mapItems { item ->
                item.copy(unit = item.unit?.let { if (it.id == null && it.name.trim().equals(name, ignoreCase = true)) made else it })
            })
        }
        val foods = result.items.flatMap { item -> listOfNotNull(item.food) + item.substitutions.orEmpty().mapNotNull { it.food } }
        for (name in foods.filter { it.id == null }.newNames { it.name }) {
            val made = client.createFood(name).mapLeft { it.toEditError() }.bind().toEdit()
            fun EditFood.resolved() = if (id == null && this.name.trim().equals(name, ignoreCase = true)) made else this
            update(result.mapItems { item ->
                item.copy(
                    food = item.food?.resolved(),
                    substitutions = item.substitutions?.map { it.copy(food = it.food?.resolved()) },
                )
            })
        }
        result
    }

    override suspend fun refreshRecipe(recipeId: String) {
        recipes.refreshRecipe(recipeId)
    }

    override suspend fun isOnline(): Boolean = client.ping().isRight()

    override suspend fun parseIngredients(lines: List<String>): Either<RecipeEditError, List<ParsedLine>> =
        client.parseIngredients(lines, IngredientReader.Standard.apiName).mapLeft { it.toEditError() }.map { parsed ->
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

    override suspend fun readIngredients(
        lines: List<String>,
        reader: IngredientReader,
        book: FoodBook?,
    ): Either<RecipeEditError, IngredientReading> = coroutineScope {
        val loading = async { book ?: loadBook() }
        either {
            val parsed = (
                if (lines.size == 1) client.parseIngredient(lines.single(), reader.apiName).map { listOf(it) }
                else client.parseIngredients(lines, reader.apiName)
                ).mapLeft { error ->
                    // A slow reader, usually AI, rather than a server that can't be reached.
                    if (error == DataError.NetworkError.RequestTimeout) RecipeEditError.Failed else error.toEditError()
                }.bind()
            // The results carry no line of ours, so a missing or extra one would pair them wrongly.
            ensure(parsed.size == lines.size) { RecipeEditError.Failed }
            val foods = loading.await()
            val names = substituteFoods(parsed.flatMap { it.ingredient.substitutions }, foods).bind()
            IngredientReading(parsed.map { it.toReadLine(names) }, foods)
        }.onLeft { loading.cancel() }
    }

    /** Null when either list can't be loaded; the pickers then search the server instead. */
    private suspend fun loadBook(): FoodBook? = coroutineScope {
        val units = async { units().getOrNull() }
        val foods = client.getAllFoods().getOrNull()?.items?.map { KnownFood(it.toEdit(), it.recipeCount) }
        val allUnits = units.await()
        if (foods == null || allUnits == null) null else FoodBook(foods, allUnits)
    }

    /** The foods [substitutions] point at, by id: the parser gives no names. */
    private suspend fun substituteFoods(
        substitutions: List<SubstitutionDto>,
        book: FoodBook?,
    ): Either<RecipeEditError, Map<String, EditFood>> = either {
        val known = book?.foods.orEmpty().associate { it.food.id to it.food }
        substitutions.mapNotNull { it.substituteFoodId }.distinct().associateWith { id ->
            known[id] ?: client.getFood(id).mapLeft { it.toEditError() }.bind().toEdit()
        }
    }

    override suspend fun searchFoods(query: String): Either<RecipeEditError, List<EditFood>> =
        client.searchFoods(query, perPage = FOOD_RESULTS).mapLeft { it.toEditError() }
            .map { page -> page.items.map { it.toEdit() } }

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

private fun <T> List<T>.newNames(name: (T) -> String): List<String> = map { name(it).trim() }.distinctBy { it.lowercase() }

private fun EditableRecipe.mapItems(change: (EditIngredient.Item) -> EditIngredient.Item): EditableRecipe =
    copy(ingredients = ingredients.map { if (it is EditIngredient.Item) change(it) else it })

private fun ParsedIngredientDto.toReadLine(substitutes: Map<String, EditFood>) = ReadLine(
    confidence = confidence.average,
    quantity = formatQuantity(ingredient.quantity),
    unit = ingredient.unit?.takeIf { it.name.isNotBlank() }?.toEditUnit(),
    food = ingredient.food?.takeIf { it.name.isNotBlank() }?.let { EditFood(it.id, it.name, it.pluralName) },
    note = ingredient.note.orEmpty(),
    substitutions = ingredient.substitutions.map { EditSubstitution(it.substituteFoodId?.let(substitutes::get), it.note.orEmpty()) },
)

private fun FoodDto.toEdit() = EditFood(id, name, pluralName)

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
