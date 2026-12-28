package dev.juanrincon.opensimmer.recipes.edit.presentation.orbit

import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditOrganizer
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import dev.juanrincon.opensimmer.recipes.edit.domain.OrganizerKind
import dev.juanrincon.opensimmer.recipes.edit.domain.PhotoEdit
import dev.juanrincon.opensimmer.recipes.edit.domain.RecipeEditError
import kotlin.time.Instant

data class RecipeEditState(
    val isLoading: Boolean = true,
    /** Set when the recipe couldn't be opened at all. */
    val loadError: RecipeEditError? = null,
    val original: EditableRecipe = EditableRecipe(),
    val draft: EditableRecipe = EditableRecipe(),
    /** The photo on the server, shown until the user picks another or removes it. */
    val photoUrl: String? = null,
    val isOffline: Boolean = false,
    val isSaving: Boolean = false,
    /** Save was tried with an empty name. */
    val showNameError: Boolean = false,
    /** The recipe changed on the server while it was being edited. */
    val conflict: ConflictInfo? = null,
    /** The ingredient being added or edited in the sheet or dialog. */
    val ingredientEditor: IngredientEditor? = null,
    val units: List<EditUnit> = emptyList(),
    val foodQuery: String = "",
    val foodResults: List<EditFood> = emptyList(),
    val isSearchingFoods: Boolean = false,
    val organizerOptions: Map<OrganizerKind, List<EditOrganizer>> = emptyMap(),
    /** Ingredients being read and checked, or null when that isn't open. */
    val check: CheckState? = null,
    val checkSetup: CheckSetup = CheckSetup(),
) {
    val isDirty: Boolean get() = draft != original
    val canSave: Boolean get() = isDirty && !isOffline && !isSaving && !isLoading
    val nameMissing: Boolean get() = showNameError && draft.name.isBlank()

    /** The units to pick from while checking: the ones read with the lines, or the editor's if those didn't load. */
    val checkUnits: List<EditUnit>
        get() = when {
            check == null -> emptyList()
            check.book != null -> check.unitChoices
            else -> units.filter { check.query.isBlank() || it.name.contains(check.query.trim(), ignoreCase = true) }
        }

    /** The name "Create …" offers in the open picker, or null when this user can't or it isn't new. */
    val checkCreatableName: String?
        get() {
            val name = check?.creatableName?.takeIf { checkSetup.canCreate } ?: return null
            // Without the full list, a name the server just found isn't new either.
            val known = if (check.picker == CheckPicker.Unit) units.map { it.name } else foodResults.map { it.name }
            return name.takeIf { check.book != null || known.none { it.equals(name, ignoreCase = true) } }
        }

    /** The photo to show: a picked file, the server's, or none. */
    val hasPhoto: Boolean
        get() = when (draft.photo) {
            PhotoEdit.Keep -> photoUrl != null
            is PhotoEdit.File, is PhotoEdit.Url -> true
            PhotoEdit.Remove -> false
        }
}

data class ConflictInfo(val savedAt: Instant?)

/** [index] is the row being edited, or null for a new ingredient added at the end. */
data class IngredientEditor(val index: Int?, val item: EditIngredient.Item)

enum class ParseMode { Paste, Match }

sealed interface RecipeEditIntent {
    // Details
    data class NameChanged(val text: String) : RecipeEditIntent
    data class DescriptionChanged(val text: String) : RecipeEditIntent
    data class ServingsChanged(val delta: Int) : RecipeEditIntent
    data class YieldQuantityChanged(val text: String) : RecipeEditIntent
    data class YieldTextChanged(val text: String) : RecipeEditIntent
    data class PrepTimeChanged(val text: String) : RecipeEditIntent
    data class CookTimeChanged(val text: String) : RecipeEditIntent
    data class TotalTimeChanged(val text: String) : RecipeEditIntent
    data class OriginalUrlChanged(val text: String) : RecipeEditIntent
    data class OrganizerToggled(val kind: OrganizerKind, val organizer: EditOrganizer) : RecipeEditIntent
    data class OrganizerRemoved(val kind: OrganizerKind, val organizer: EditOrganizer) : RecipeEditIntent
    /** A name typed in the picker that doesn't exist yet: added now, created on Save. */
    data class OrganizerCreated(val kind: OrganizerKind, val name: String) : RecipeEditIntent

    // Photo
    class PhotoPicked(val bytes: ByteArray, val extension: String) : RecipeEditIntent
    data class PhotoUrlChosen(val url: String) : RecipeEditIntent
    data object PhotoRemoved : RecipeEditIntent

    // Ingredients
    /** Opens the editor on the item at [index], or a new one when null. */
    data class OpenIngredient(val index: Int?) : RecipeEditIntent
    data class EditingQuantityChanged(val text: String) : RecipeEditIntent
    data class EditingNoteChanged(val text: String) : RecipeEditIntent
    data class EditingUnitPicked(val unit: EditUnit?) : RecipeEditIntent
    data class EditingFoodPicked(val food: EditFood?) : RecipeEditIntent
    /** A unit or food typed in the picker that doesn't exist yet; created on Save. */
    data class EditingUnitCreated(val name: String) : RecipeEditIntent
    data class EditingFoodCreated(val name: String) : RecipeEditIntent
    data object EditingSubstitutionAdded : RecipeEditIntent
    data class EditingSubstitutionNoteChanged(val index: Int, val text: String) : RecipeEditIntent
    /** Null is "No food, just the note". */
    data class EditingSubstitutionFoodPicked(val index: Int, val food: EditFood?) : RecipeEditIntent
    data class EditingSubstitutionRemoved(val index: Int) : RecipeEditIntent
    data object CommitIngredient : RecipeEditIntent
    data object CloseIngredient : RecipeEditIntent
    data object DeleteIngredient : RecipeEditIntent
    data object AddSection : RecipeEditIntent
    data class SectionTitleChanged(val key: String, val title: String) : RecipeEditIntent
    data class RemoveSection(val key: String) : RecipeEditIntent
    data class MoveIngredient(val from: Int, val to: Int) : RecipeEditIntent
    data object LoadUnits : RecipeEditIntent
    data class FoodQueryChanged(val query: String) : RecipeEditIntent

    // Steps
    data object AddStep : RecipeEditIntent
    data class StepTextChanged(val key: String, val text: String) : RecipeEditIntent
    /** The section heading above the step. */
    data class StepTitleChanged(val key: String, val title: String) : RecipeEditIntent
    /** The step's own title. */
    data class StepSummaryChanged(val key: String, val summary: String) : RecipeEditIntent
    /** Starts a section heading above the step, or removes the one it has. */
    data class StepSectionToggled(val key: String) : RecipeEditIntent
    data class StepTimerChanged(val key: String, val minutes: Int) : RecipeEditIntent
    data class StepLinkToggled(val stepKey: String, val ingredientKey: String) : RecipeEditIntent
    data class MoveStep(val from: Int, val to: Int) : RecipeEditIntent
    data class DeleteStep(val key: String) : RecipeEditIntent

    // Nutrition and notes
    data class NutrientChanged(val nutrient: Nutrient, val value: String) : RecipeEditIntent
    data object AddNote : RecipeEditIntent
    data class NoteTitleChanged(val key: String, val title: String) : RecipeEditIntent
    data class NoteTextChanged(val key: String, val text: String) : RecipeEditIntent
    data class DeleteNote(val key: String) : RecipeEditIntent

    // Saving
    data object Save : RecipeEditIntent
    /** From the conflict dialog: replace the other person's changes. */
    data object SaveAnyway : RecipeEditIntent
    data object DismissConflict : RecipeEditIntent
    /** Confirmed discard (or the conflict dialog's "discard mine"): the draft is thrown away. */
    data object Discard : RecipeEditIntent
    /** The conflict dialog's "discard mine": throw the draft away and fetch the other changes. */
    data object DiscardForLatest : RecipeEditIntent
    /** The snackbar's Undo. */
    data object Undo : RecipeEditIntent
}

/** Snackbar messages. [undo] adds an Undo action. */
sealed interface EditMessage {
    val undo: Boolean get() = false

    data object NameRequired : EditMessage
    data object Saved : EditMessage
    /** Saved, but the server didn't take "Next time, read … as …". */
    data object SavedWithoutAliases : EditMessage
    data object Resumed : EditMessage
    data object IngredientDeleted : EditMessage { override val undo = true }
    data object StepDeleted : EditMessage { override val undo = true }
    data object PhotoRemoved : EditMessage { override val undo = true }
    data object PhotoReady : EditMessage
    data class IngredientsAdded(val count: Int) : EditMessage
    data class IngredientsMatched(val count: Int) : EditMessage
    data object SaveFailed : EditMessage
    data object SaveOffline : EditMessage
    data object Forbidden : EditMessage
    data object NeedsConnection : EditMessage
    /** One ingredient couldn't be read again; its fields stay as they were. */
    data object ReadFailed : EditMessage
}

sealed interface RecipeEditSideEffect {
    data class ShowMessage(val message: EditMessage) : RecipeEditSideEffect

    /** Leave the editor. */
    data object Close : RecipeEditSideEffect
}
