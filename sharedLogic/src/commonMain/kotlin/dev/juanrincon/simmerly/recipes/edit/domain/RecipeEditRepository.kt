package dev.juanrincon.simmerly.recipes.edit.domain

import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Opening, drafting and saving a recipe edit. Edits stay on the device (in a draft) until [save];
 * new foods, units and organizers are only created on the server then.
 */
interface RecipeEditRepository {
    /**
     * The editor's starting point. A draft left from before wins; otherwise the recipe is read from
     * the server, or from the cache when the server can't be reached.
     */
    suspend fun open(recipeId: String): Either<RecipeEditError, EditSession>

    /** Keeps [draft] on the device. Cheap enough to call on every change (callers debounce). */
    suspend fun saveDraft(session: EditSession, draft: EditableRecipe)

    /** Copies a picked picture into app storage, for [PhotoEdit.File]. */
    suspend fun storePhoto(recipeId: String, bytes: ByteArray, extension: String): PhotoEdit.File

    /** Throws the draft (and any picked photo) away. */
    suspend fun discard(recipeId: String)

    /**
     * Sends [draft] to the server. Unless [force], fails with [RecipeEditError.Conflict] when the
     * recipe changed on the server since editing started. On success the draft is gone and the
     * cached recipe is refreshed. The draft's new foods, units and organizers
     * keep the ids they got even when a later part fails, so trying again doesn't make them twice.
     */
    suspend fun save(session: EditSession, draft: EditableRecipe, force: Boolean): Either<RecipeEditError, SavedRecipe>

    /** Reads the recipe from the server into the cache, so the recipe page shows the latest. */
    suspend fun refreshRecipe(recipeId: String)

    /** Whether the server can be reached now. */
    suspend fun isOnline(): Boolean

    /** Asks the server to split each line into amount, unit, food and note. */
    suspend fun parseIngredients(lines: List<String>): Either<RecipeEditError, List<ParsedLine>>

    /**
     * Asks the server to split [lines] with [reader], and loads every food and unit to match against
     * unless [book] already has them. Gives exactly one result for each line, in order, or fails.
     */
    suspend fun readIngredients(
        lines: List<String>,
        reader: IngredientReader,
        book: FoodBook? = null,
    ): Either<RecipeEditError, IngredientReading>

    /** Foods for the picker, matching [query]. */
    suspend fun searchFoods(query: String): Either<RecipeEditError, List<EditFood>>

    /** Every unit for the picker. */
    suspend fun units(): Either<RecipeEditError, List<EditUnit>>

    /** Categories, tags or tools for the picker, as last synced, with how many recipes use each. */
    fun organizers(kind: OrganizerKind): Flow<List<EditOrganizer>>
}

/**
 * [dateUpdated] is the recipe's new one, the base for any later save. [aliasesSaved] is false when
 * the recipe was saved but the server didn't take a food's other name.
 */
data class SavedRecipe(val dateUpdated: String, val aliasesSaved: Boolean = true)

/**
 * An edit in progress. [original] is the starting copy, compared with the draft to know what
 * changed; [baseDateUpdated] is when the recipe was last saved on the server at that point.
 * [resumed] is true when an older draft was picked up. [offline] when the server couldn't be read.
 */
data class EditSession(
    val recipeId: String,
    val original: EditableRecipe,
    val draft: EditableRecipe,
    val baseDateUpdated: String,
    val photoUrl: String?,
    val resumed: Boolean,
    val offline: Boolean,
)

/** One pasted or matched line, as the server split it. [needsCheck] when it isn't sure. */
data class ParsedLine(
    val input: String,
    val item: EditIngredient.Item,
    val confidence: Double?,
    val newFood: Boolean,
) {
    val needsCheck: Boolean get() = newFood || (confidence != null && confidence < LOW_CONFIDENCE)

    companion object {
        const val LOW_CONFIDENCE = 0.7
    }
}

sealed interface RecipeEditError {
    /** No answer from the server: offline or unreachable. */
    data object Offline : RecipeEditError

    /** The recipe isn't cached and the server couldn't be read. */
    data object NotFound : RecipeEditError

    /** Someone saved the recipe on the server while it was being edited, at [savedAt]. */
    data class Conflict(val savedAt: Instant?) : RecipeEditError

    /** The server refused: the recipe is locked, or its household blocks edits from others. */
    data object Forbidden : RecipeEditError

    /** Anything else; the draft is kept. */
    data object Failed : RecipeEditError
}
