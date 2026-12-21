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
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.ParsedLine
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import kotlinx.coroutines.flow.Flow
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
    var saveResult: Either<RecipeEditError, String> = "2026-12-21T09:00:00Z".right()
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

    override suspend fun save(session: EditSession, draft: EditableRecipe, force: Boolean): Either<RecipeEditError, String> {
        saves += draft to force
        saveResult.onRight {
            // What the real one does: the saved recipe is the new starting point.
            openResult = openResult.map { it.copy(original = draft.copy(photo = PhotoEdit.Keep), draft = draft.copy(photo = PhotoEdit.Keep), baseDateUpdated = it.baseDateUpdated) }
        }
        return saveResult
    }

    val refreshed = mutableListOf<String>()

    override suspend fun refreshRecipe(recipeId: String) {
        refreshed += recipeId
    }

    override suspend fun isOnline(): Boolean = online

    override suspend fun parseIngredients(lines: List<String>) = parseResult

    override suspend fun searchFoods(query: String): Either<RecipeEditError, List<EditFood>> =
        listOf(EditFood("f2", "Rice")).right()

    override suspend fun units(): Either<RecipeEditError, List<EditUnit>> =
        listOf(EditUnit("u1", "cup", "cups", "c")).right()

    override fun organizers(kind: OrganizerKind): Flow<List<EditOrganizer>> =
        flowOf(listOf(EditOrganizer("t1", "Weeknight")))

}
