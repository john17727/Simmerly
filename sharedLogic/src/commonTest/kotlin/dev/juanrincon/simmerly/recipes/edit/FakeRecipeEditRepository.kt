package dev.juanrincon.simmerly.recipes.edit

import arrow.core.Either
import arrow.core.right
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.EditStep
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.FoodBook
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReaderPreference
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReading
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.ParsedLine
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.ReadLine
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.domain.SavedRecipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

fun anEditableRecipe() = EditableRecipe(
    name = "Sheet Pan Chicken",
    servings = 4,
    ingredients = listOf(
        EditIngredient.Item(key = "pepper", quantity = "1", food = EditFood("f1", "Black pepper")),
        EditIngredient.Item(key = "rice", raw = "3 cups cooked rice"),
    ),
    steps = listOf(EditStep(key = "s1", id = "step-1", text = "Bake.", linkedKeys = listOf("pepper"))),
)

class FakeRecipeEditRepository : RecipeEditRepository {
    var openResult: Either<RecipeEditError, EditSession> =
        EditSession("recipe-1", anEditableRecipe(), anEditableRecipe(), "2026-12-20T10:00:00Z", null, resumed = false, offline = false).right()
    var saveResult: Either<RecipeEditError, SavedRecipe> = SavedRecipe("2026-12-21T09:00:00Z").right()
    /** What the real one keeps in the draft when a save fails: the ids of what it made. */
    var resolveOnSave: (EditableRecipe) -> EditableRecipe = { it }
    var parseResult: Either<RecipeEditError, List<ParsedLine>> = emptyList<ParsedLine>().right()
    var online = true

    val savedDrafts = mutableListOf<EditableRecipe>()
    val saves = mutableListOf<Pair<EditableRecipe, Boolean>>()
    var discarded = 0
    var opens = 0

    override suspend fun open(recipeId: String): Either<RecipeEditError, EditSession> {
        opens++
        return openResult
    }

    override suspend fun saveDraft(session: EditSession, draft: EditableRecipe) {
        savedDrafts += draft
    }

    override suspend fun storePhoto(recipeId: String, bytes: ByteArray, extension: String) =
        PhotoEdit.File("/drafts/$recipeId.$extension", extension)

    override suspend fun discard(recipeId: String) {
        discarded++
    }

    override suspend fun save(session: EditSession, draft: EditableRecipe, force: Boolean): Either<RecipeEditError, SavedRecipe> {
        saves += draft to force
        saveResult.onRight {
            // What the real one does: the saved recipe is the new starting point.
            openResult = openResult.map { it.copy(original = draft.copy(photo = PhotoEdit.Keep), draft = draft.copy(photo = PhotoEdit.Keep), baseDateUpdated = it.baseDateUpdated) }
        }
        saveResult.onLeft { openResult = openResult.map { it.copy(draft = resolveOnSave(draft)) } }
        return saveResult
    }

    val refreshed = mutableListOf<String>()

    override suspend fun refreshRecipe(recipeId: String) {
        refreshed += recipeId
    }

    override suspend fun isOnline(): Boolean = online

    override suspend fun parseIngredients(lines: List<String>) = parseResult

    /** What [readIngredients] answers; by default each line is a sure "1 {line}" with that food. */
    var read: suspend (List<String>, IngredientReader) -> Either<RecipeEditError, IngredientReading> = { lines, _ ->
        IngredientReading(lines.map { ReadLine(0.95, "1", null, EditFood("id-$it", it), "") }, book).right()
    }
    var book: FoodBook? = FoodBook(emptyList(), emptyList())
    val reads = mutableListOf<Pair<List<String>, IngredientReader>>()

    override suspend fun readIngredients(lines: List<String>, reader: IngredientReader, book: FoodBook?): Either<RecipeEditError, IngredientReading> {
        reads += lines to reader
        return read(lines, reader)
    }

    override suspend fun searchFoods(query: String): Either<RecipeEditError, List<EditFood>> =
        listOf(EditFood("f2", "Rice")).right()

    override suspend fun units(): Either<RecipeEditError, List<EditUnit>> =
        listOf(EditUnit("u1", "cup", "cups", "c")).right()

    override fun organizers(kind: OrganizerKind): Flow<List<EditOrganizer>> =
        flowOf(listOf(EditOrganizer("t1", "Weeknight")))

}

class FakeIngredientReaderPreference(override val default: IngredientReader = IngredientReader.Standard) : IngredientReaderPreference {
    val chosen = MutableStateFlow(default)
    override fun observe(): Flow<IngredientReader> = chosen
    override suspend fun set(reader: IngredientReader) {
        chosen.value = reader
    }
}
