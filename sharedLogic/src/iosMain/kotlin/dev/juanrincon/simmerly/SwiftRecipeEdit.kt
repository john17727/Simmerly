package dev.juanrincon.simmerly

import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.Nutrient
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.amountText
import dev.juanrincon.simmerly.recipes.edit.domain.displayText
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ConflictInfo
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.IngredientEditor
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseReview
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState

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
)

val RecipeEditState.ingredientRows: List<EditIngredientRow>
    get() = draft.ingredients.map { row ->
        when (row) {
            is EditIngredient.Section -> EditIngredientRow(row.key, isSection = true, isPlainText = false, title = row.title, amount = "", note = "")
            is EditIngredient.Item -> EditIngredientRow(
                key = row.key,
                isSection = false,
                isPlainText = row.isPlainText,
                title = if (row.isPlainText) row.raw else row.food?.name ?: row.note.ifBlank { row.raw },
                amount = if (row.isPlainText) "" else row.amountText(),
                note = if (row.food != null) row.note else "",
            )
        }
    }

/** An ingredient a step can be linked to, by its short name. */
class EditLinkRow internal constructor(val key: String, val label: String, val amount: String)

val RecipeEditState.linkRows: List<EditLinkRow>
    get() = draft.items.map { item ->
        EditLinkRow(
            key = item.key,
            label = item.food?.name ?: item.raw.ifBlank { item.note }.ifBlank { "Ingredient" },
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
val IngredientEditor.canCommit: Boolean get() = item.food != null || item.raw.isNotBlank() || item.note.isNotBlank()

/** One line to check after pasting or matching. */
class ParseReviewRow internal constructor(
    val index: Int,
    val input: String,
    val asText: Boolean,
    val needsCheck: Boolean,
    val amount: String,
    val food: String?,
    val newFood: Boolean,
    val note: String,
    val missingAmount: Boolean,
)

val ParseReview.reviewRows: List<ParseReviewRow>
    get() = rows.mapIndexed { index, row ->
        val line = row.line
        ParseReviewRow(
            index = index,
            input = line.input,
            asText = row.asText,
            needsCheck = line.needsCheck,
            amount = line.item.amountText(),
            food = line.item.food?.name,
            newFood = line.newFood,
            note = line.item.note,
            missingAmount = line.item.quantity.isBlank(),
        )
    }

/** The review of a Match to foods, rather than of a pasted list. */
val ParseReview.isMatch: Boolean get() = mode == ParseMode.Match
