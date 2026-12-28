@file:Suppress("unused") // Used from Swift

package dev.juanrincon.opensimmer

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditOrganizer
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReader
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import dev.juanrincon.opensimmer.recipes.edit.domain.OrganizerKind
import dev.juanrincon.opensimmer.recipes.edit.domain.PhotoEdit
import dev.juanrincon.opensimmer.recipes.edit.domain.RecipeEditError
import dev.juanrincon.opensimmer.recipes.edit.domain.amountText
import dev.juanrincon.opensimmer.recipes.edit.domain.displayText
import dev.juanrincon.opensimmer.recipes.edit.domain.organizers
import dev.juanrincon.opensimmer.recipes.edit.domain.sameAs
import dev.juanrincon.opensimmer.recipes.edit.domain.takenFoods
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ConflictInfo
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.IngredientEditor
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState

/*
 * The recipe editor for Swift. Swift export can't read maps keyed by a Kotlin enum, and lists of
 * sealed types or their nested classes are awkward to use from Swift, so these hand over plain
 * rows instead. Being in the root package, the extensions arrive as Swift extensions on their
 * receivers.
 */

/** `description`, which Swift export drops because every Swift object has one already. */
val EditableRecipe.descriptionText: String get() = description

/** A row of the ingredient list: a section, or an ingredient ([title] is its food or typed line). */
class EditIngredientRow internal constructor(
    val key: String,
    val isSection: Boolean,
    val isPlainText: Boolean,
    val title: String,
    val amount: String,
    val note: String,
    val substitutions: UiText?,
)

val RecipeEditState.ingredientRows: List<EditIngredientRow>
    get() = draft.ingredients.map { row ->
        when (row) {
            is EditIngredient.Section -> EditIngredientRow(row.key, isSection = true, isPlainText = false, title = row.title, amount = "", note = "", substitutions = null)
            is EditIngredient.Item -> EditIngredientRow(
                key = row.key,
                isSection = false,
                isPlainText = row.isPlainText,
                title = row.label,
                amount = if (row.isPlainText) "" else row.amountText(),
                note = if (row.food != null || row.linkedRecipe != null) row.note else "",
                substitutions = row.substitutionText,
            )
        }
    }

/** An ingredient a step can be linked to, by its short name; blank while it has none. */
class EditLinkRow internal constructor(val key: String, val label: String, val amount: String)

val RecipeEditState.linkRows: List<EditLinkRow>
    get() = draft.items.map { item ->
        EditLinkRow(
            key = item.key,
            label = item.label,
            amount = if (item.isPlainText) "" else item.amountText(),
        )
    }

fun RecipeEditState.nutrientValue(nutrient: Nutrient): String = draft.nutrition[nutrient].orEmpty()

fun RecipeEditState.chosenOrganizers(kind: OrganizerKind): List<EditOrganizer> = draft.organizers(kind)

/** A row of the category, tag or tool picker. */
class EditOrganizerRow internal constructor(val organizer: EditOrganizer, val isChosen: Boolean) {
    val id: String get() = organizer.id ?: "new:${organizer.name.lowercase()}"
    val isNew: Boolean get() = organizer.id == null
}

/** Everything on the server plus what was just made here, narrowed to [query]. */
fun RecipeEditState.organizerRows(kind: OrganizerKind, query: String): List<EditOrganizerRow> {
    val chosen = draft.organizers(kind)
    val text = query.trim()
    return organizerPool(kind)
        .filter { text.isEmpty() || it.name.contains(text, ignoreCase = true) }
        .map { option -> EditOrganizerRow(option, chosen.any { it.matches(option) }) }
}

/** Whether [name] could be added as a new category, tag or tool. */
fun RecipeEditState.canCreateOrganizer(kind: OrganizerKind, name: String): Boolean =
    name.isNotBlank() && organizerPool(kind).none { it.name.equals(name.trim(), ignoreCase = true) }

private fun RecipeEditState.organizerPool(kind: OrganizerKind): List<EditOrganizer> =
    (organizerOptions[kind].orEmpty() + draft.organizers(kind).filter { it.id == null })
        .distinctBy { it.id ?: it.name.lowercase() }

private fun EditOrganizer.matches(other: EditOrganizer) =
    if (id != null && other.id != null) id == other.id else name.equals(other.name, ignoreCase = true)

fun RecipeEditState.unitRows(query: String): List<EditUnit> {
    val q = query.trim()
    return units.filter {
        q.isEmpty() || it.name.contains(q, true) || it.abbreviation.contains(q, true) || it.pluralName?.contains(q, true) == true
    }
}

fun RecipeEditState.canCreateUnit(name: String): Boolean =
    name.isNotBlank() && units.none { it.name.equals(name.trim(), ignoreCase = true) }

fun RecipeEditState.canCreateFood(name: String): Boolean =
    name.isNotBlank() && foodResults.none { it.name.equals(name.trim(), ignoreCase = true) }

/** A picked photo waiting to upload, on this device. */
val RecipeEditState.photoFilePath: String? get() = (draft.photo as? PhotoEdit.File)?.path

/** The photo to load from the web: one picked by its address, or the server's. */
val RecipeEditState.photoWebAddress: String?
    get() = when (val photo = draft.photo) {
        PhotoEdit.Keep -> photoUrl
        is PhotoEdit.Url -> photo.url
        else -> null
    }

/** The recipe couldn't be opened because the server is out of reach. */
val RecipeEditState.failedOffline: Boolean get() = loadError == RecipeEditError.Offline

/** Seconds since 1970 of the other person's save, when the server said. */
val ConflictInfo.savedAtSeconds: Double? get() = savedAt?.let { it.toEpochMilliseconds() / 1000.0 }

// The ingredient being edited. Its item is a nested class, so its fields are read through these.

val IngredientEditor.isNew: Boolean get() = index == null
val IngredientEditor.quantity: String get() = item.quantity
val IngredientEditor.unit: EditUnit? get() = item.unit
val IngredientEditor.food: EditFood? get() = item.food
val IngredientEditor.note: String get() = item.note
val IngredientEditor.importedText: String get() = item.raw
val IngredientEditor.showsAs: String get() = item.displayText()
val IngredientEditor.canCommit: Boolean
    get() = item.food != null || item.linkedRecipe != null || item.raw.isNotBlank() || item.note.isNotBlank()

/** What the ingredient may be replaced with; empty too when that isn't known. */
val IngredientEditor.substitutions: List<EditSubstitution> get() = item.substitutions.orEmpty()

/** Whether to offer substitutions: not while they're unknown, nor for plain text or a linked recipe. */
val IngredientEditor.takesSubstitutions: Boolean
    get() = item.substitutions != null && item.linkedRecipe == null && (item.food != null || item.raw.isBlank())

/** The foods found for the substitution at [index], without the ones the ingredient already has. */
fun RecipeEditState.substituteFoods(index: Int): List<EditFood> {
    val item = ingredientEditor?.item ?: return emptyList()
    val taken = item.substitutions.orEmpty().takenFoods(item.food, index)
    return foodResults.filter { food -> taken.none { it.sameAs(food) } }
}

fun EditFood.isSame(other: EditFood?): Boolean = other != null && sameAs(other)

// Checking ingredients. Phases and pickers are read as plain values, and lists of enums as rows.

/** Checking a Match to foods, rather than a pasted list. */
val CheckState.isMatch: Boolean get() = mode == ParseMode.Match
val CheckState.isReading: Boolean get() = phase == CheckPhase.Reading
val CheckState.isFailed: Boolean get() = phase == CheckPhase.Failed

val CheckState.isPickingFood: Boolean get() = picker == CheckPicker.Food
val CheckState.isPickingUnit: Boolean get() = picker == CheckPicker.Unit
val CheckState.pickingSubstitute: Int? get() = (picker as? CheckPicker.Substitute)?.index

/** Where [line] is among the ones that needed a look, from 1. */
fun CheckState.position(line: CheckLine): Int = flagged.indexOfFirst { it.key == line.key } + 1

/** Whether [food] is the one picked in the open food or substitute picker; null is no food. */
fun CheckState.isPicked(food: EditFood?): Boolean {
    val line = current ?: return false
    val picked = when (val target = picker) {
        is CheckPicker.Substitute -> line.substitutions.getOrNull(target.index)?.food
        else -> line.food
    }
    return if (food == null) picked == null else food.isSame(picked)
}

/** A way of reading again. */
class ReaderRow internal constructor(val reader: IngredientReader, val isCurrent: Boolean) {
    val id: String get() = reader.apiName
}

/** The ways this server can read, marking the one used last. */
val RecipeEditState.readerRows: List<ReaderRow>
    get() = checkSetup.readers.map { ReaderRow(it, it == check?.reader) }

/** The line as the list shows it once it's settled. */
val CheckLine.settledAmount: String get() = toItem().amountText()
val CheckLine.settledText: String get() = toItem().displayText().markdownToPlainText()
val CheckLine.settledSubstitutions: UiText? get() = toItem().substitutionText

/** What the line will read as, for "Shows as". */
val CheckLine.showsAs: String get() = preview().displayText()
