package dev.juanrincon.opensimmer.recipes.edit.presentation.orbit

import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckSource
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.FoodBook
import dev.juanrincon.opensimmer.recipes.edit.domain.FoodChoices
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReader
import dev.juanrincon.opensimmer.recipes.edit.domain.KnownFood
import dev.juanrincon.opensimmer.recipes.edit.domain.choices
import dev.juanrincon.opensimmer.recipes.edit.domain.suggestionFor
import dev.juanrincon.opensimmer.recipes.edit.domain.takenFoods

/** What this user can do while checking, from the group's settings and their permissions. */
data class CheckSetup(
    val reader: IngredientReader = IngredientReader.Standard,
    /** The group's AI provider, or null when AI is off. */
    val aiProvider: String? = null,
    /** Needed to add foods and units, and to teach the server another name for one. */
    val canCreate: Boolean = false,
) {
    val readers: List<IngredientReader>
        get() = IngredientReader.entries.filter { it != IngredientReader.Ai || aiProvider != null }
}

enum class CheckPhase { Reading, Failed, Ready }

/** The picker open on the current line. */
sealed interface CheckPicker {
    data object Food : CheckPicker
    data object Unit : CheckPicker
    data class Substitute(val index: Int) : CheckPicker
}

/** Checking pasted or plain-text ingredients, from reading them to adding them to the draft. */
data class CheckState(
    val mode: ParseMode,
    val sources: List<CheckSource>,
    val reader: IngredientReader,
    val phase: CheckPhase = CheckPhase.Reading,
    val lines: List<CheckLine> = emptyList(),
    /** The line open on its own, or null for the list. Kept here so folding the phone keeps it. */
    val index: Int? = null,
    /** Wide layouts open the first line to check beside the list. */
    val opensFirst: Boolean = false,
    /** The current line is being read again. */
    val isRereading: Boolean = false,
    /** Every food and unit. Null when they couldn't be loaded; the server is searched instead. */
    val book: FoodBook? = null,
    val picker: CheckPicker? = null,
    val query: String = "",
    /** Tells a late answer from the read that's current. */
    internal val readId: Int = 0,
) {
    val current: CheckLine? get() = index?.let(lines::getOrNull)

    val flagged: List<CheckLine> get() = lines.filter { it.flagged }
    val ready: List<CheckLine> get() = lines.filterNot { it.flagged }
    val leftToCheck: Int get() = lines.count { it.needsCheck }

    /** How many ingredients come out of this, as text or split. */
    val keptCount: Int get() = lines.count { !it.removed }

    /** Whether another line needs a look after the current one: "Next" rather than "Done". */
    val hasNext: Boolean get() = current?.flagged == true && lines.withIndex().any { [i, line] -> i != index && line.needsCheck }

    /** The food to offer for the current line's unknown one. */
    val suggestion: KnownFood?
        get() = current?.takeIf { it.foodIsMissing }?.missingFood?.let { book?.foods?.suggestionFor(it) }

    /** What the open food or substitute picker lists. [searched] stands in when there's no [book]. */
    fun foodChoices(searched: List<EditFood>): FoodChoices {
        val line = current ?: return FoodChoices(emptyList(), emptyList())
        val target = picker
        val sub = (target as? CheckPicker.Substitute)?.let { line.substitutions.getOrNull(it.index) }
        val wanted = if (sub != null) sub.food?.name ?: sub.note else line.missingFood ?: line.food?.name.orEmpty()
        val except = if (target is CheckPicker.Substitute) line.substitutions.takenFoods(line.food, target.index) else emptyList()
        return (book?.foods ?: searched.map { KnownFood(it) }).choices(query, wanted, except)
    }

    val unitChoices: List<EditUnit>
        get() {
            val q = query.trim()
            return book?.units.orEmpty().filter { unit ->
                q.isEmpty() || listOfNotNull(unit.name, unit.pluralName, unit.abbreviation).any { it.contains(q, ignoreCase = true) }
            }
        }

    /** The name "Create …" offers in the open picker, or null when there's nothing new to create. */
    val creatableName: String?
        get() {
            val line = current ?: return null
            val typed = query.trim()
            return when (picker) {
                CheckPicker.Food -> typed.ifEmpty { line.missingFood.orEmpty() }
                    .takeIf { name -> book?.foods.orEmpty().none { it.food.name.equals(name, true) || it.food.pluralName.equals(name, true) } }
                CheckPicker.Unit -> typed.ifEmpty { line.missingUnit.orEmpty() }
                    .takeIf { name -> book?.units.orEmpty().none { it.name.equals(name, true) || it.pluralName.equals(name, true) } }
                // As in Mealie, a food you don't have goes in the note.
                is CheckPicker.Substitute, null -> null
            }?.ifEmpty { null }
        }
}

/** Everything the check screens do. "The current line" is the one open on its own. */
sealed interface CheckIntent : RecipeEditIntent {
    data class ReadPasted(val text: String, val openFirst: Boolean = false) : CheckIntent
    data class ReadPlainText(val openFirst: Boolean = false) : CheckIntent
    /** Starts over with [reader], or tries the same one again when null. */
    data class ReadAllAgain(val reader: IngredientReader? = null) : CheckIntent
    /** Reads only the current line again. */
    data class ReadOneAgain(val reader: IngredientReader) : CheckIntent

    /** Opens the line with [key]. */
    data class Open(val key: String) : CheckIntent
    /** Opens the first line that needs a look. */
    data object Start : CheckIntent
    data object BackToList : CheckIntent
    data object Next : CheckIntent
    data object KeepAsText : CheckIntent
    data object Remove : CheckIntent
    /** Takes "Keep as text" or "Remove" back. */
    data object Restore : CheckIntent

    data class QuantityChanged(val text: String) : CheckIntent
    data class NoteChanged(val text: String) : CheckIntent
    /** Picks for the open picker's target; null is "No food, just the note". */
    data class FoodPicked(val food: EditFood?) : CheckIntent
    /** Null is "No unit". */
    data class UnitPicked(val unit: EditUnit?) : CheckIntent
    /** Made on Save. A blank [name] takes the one that was read. */
    data class FoodCreated(val name: String = "") : CheckIntent
    data class UnitCreated(val name: String = "") : CheckIntent
    data object SuggestionUsed : CheckIntent
    /** "Next time, read … as …". */
    data object RememberToggled : CheckIntent
    /** Adds the words the picked food left out to the note. */
    data object LeftoverAdded : CheckIntent
    data object SubstitutionAdded : CheckIntent
    data class SubstitutionNoteChanged(val index: Int, val text: String) : CheckIntent
    data class SubstitutionRemoved(val index: Int) : CheckIntent

    data class PickerOpened(val picker: CheckPicker) : CheckIntent
    data class QueryChanged(val query: String) : CheckIntent
    data object PickerClosed : CheckIntent

    /** Adds or replaces the ingredients. Lines still to check stay as text. */
    data object Apply : CheckIntent
    /** After a failed read: adds the pasted lines as they are. */
    data object AddAsText : CheckIntent
    data object Close : CheckIntent
}
