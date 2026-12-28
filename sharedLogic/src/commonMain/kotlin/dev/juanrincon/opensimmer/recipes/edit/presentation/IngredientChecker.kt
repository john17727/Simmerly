package dev.juanrincon.opensimmer.recipes.edit.presentation

import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.FoodAlias
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReading
import dev.juanrincon.opensimmer.recipes.edit.domain.KnownFood
import dev.juanrincon.opensimmer.recipes.edit.domain.nextToCheck
import dev.juanrincon.opensimmer.recipes.edit.domain.sameAs
import dev.juanrincon.opensimmer.recipes.edit.domain.toLine
import dev.juanrincon.opensimmer.recipes.edit.domain.withFood
import dev.juanrincon.opensimmer.recipes.edit.domain.withNote
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode

/*
 * What checking ingredients does to its state, without the parts that need the server or the
 * draft: RecipeEditViewModel does the reading and calls these.
 */

/** The state after [intent]. Reading, applying and closing are the view model's. */
internal fun CheckState.after(intent: CheckIntent): CheckState = when (intent) {
    is CheckIntent.Open -> show(lines.indexOfFirst { it.key == intent.key }.takeIf { it >= 0 })
    CheckIntent.Start -> show(lines.indexOfFirst { it.needsCheck }.takeIf { it >= 0 })
    CheckIntent.BackToList -> show(null)
    CheckIntent.Next -> change { copy(done = !isUnsettled) }.moveOn()
    CheckIntent.KeepAsText -> change { copy(asText = true) }.moveOn()
    CheckIntent.Remove -> change { copy(removed = true) }.moveOn()
    CheckIntent.Restore -> change { copy(asText = false, removed = false) }

    is CheckIntent.QuantityChanged -> change { copy(quantity = intent.text) }
    is CheckIntent.NoteChanged -> change { copy(note = intent.text) }
    is CheckIntent.FoodPicked -> when (val target = picker) {
        is CheckPicker.Substitute -> change { copy(substitutions = substitutions.withFood(target.index, intent.food)) }
        else -> change { withFood(intent.food) }
    }.closePicker()
    is CheckIntent.UnitPicked -> change { copy(unit = intent.unit, noUnit = intent.unit == null) }.closePicker()
    is CheckIntent.FoodCreated -> create(intent.name, { missingFood }) { name -> addFood(name) }
    is CheckIntent.UnitCreated -> create(intent.name, { missingUnit }) { name -> addUnit(name) }
    CheckIntent.SuggestionUsed -> suggestion?.let { change { withFood(it.food) } } ?: this
    CheckIntent.RememberToggled -> change { copy(remember = !remember && standsInFor != null) }
    CheckIntent.LeftoverAdded -> change {
        copy(note = listOfNotNull(leftover, note.takeIf { it.isNotBlank() }).joinToString(", "))
    }
    CheckIntent.SubstitutionAdded -> change { copy(substitutions = substitutions + EditSubstitution()) }
    is CheckIntent.SubstitutionNoteChanged -> change { copy(substitutions = substitutions.withNote(intent.index, intent.text)) }
    is CheckIntent.SubstitutionRemoved ->
        change { copy(substitutions = substitutions.filterIndexed { i, _ -> i != intent.index }) }.closePicker()

    is CheckIntent.PickerOpened -> copy(picker = intent.picker, query = "")
    is CheckIntent.QueryChanged -> copy(query = intent.query)
    CheckIntent.PickerClosed -> closePicker()

    is CheckIntent.ReadPasted, is CheckIntent.ReadPlainText, is CheckIntent.ReadAllAgain, is CheckIntent.ReadOneAgain,
    CheckIntent.Apply, CheckIntent.AddAsText, CheckIntent.Close -> this
}

/** The state once every line was read. */
internal fun CheckState.withReading(reading: IngredientReading): CheckState {
    val lines = sources.zip(reading.lines) { source, read -> source.toLine(read) }
    return copy(
        phase = CheckPhase.Ready,
        lines = lines,
        book = reading.book ?: book,
        index = if (opensFirst) lines.indexOfFirst { it.needsCheck }.takeIf { it >= 0 } else null,
    )
}

private fun CheckState.show(index: Int?) = copy(index = index).closePicker()

private fun CheckState.closePicker() = copy(picker = null, query = "")

private fun CheckState.change(change: CheckLine.() -> CheckLine): CheckState =
    copy(lines = lines.mapIndexed { i, line -> if (i == index) line.change() else line })

/** After a flagged line comes the next one to check; anything else goes back to the list. */
private fun CheckState.moveOn(): CheckState {
    val from = index ?: return this
    return show(if (lines[from].flagged) lines.nextToCheck(from) else null)
}

/** A different food is a different promise, so "Next time, read … as …" starts over. */
private fun CheckLine.withFood(food: EditFood?) = copy(food = food, remember = false)

private fun CheckState.create(name: String, read: CheckLine.() -> String?, add: CheckState.(String) -> CheckState): CheckState {
    val wanted = name.trim().ifEmpty { current?.read()?.trim().orEmpty() }
    return if (wanted.isEmpty()) this else add(wanted).closePicker()
}

/** Also listed for the other lines, so the same new food isn't typed twice. */
private fun CheckState.addFood(name: String): CheckState {
    val typed = EditFood(id = null, name = name.replaceFirstChar { it.uppercase() })
    val known = book?.foods?.firstOrNull { it.food.sameAs(typed) }?.food
    return change { withFood(known ?: typed) }
        .copy(book = if (known == null) book?.copy(foods = book.foods + KnownFood(typed)) else book)
}

private fun CheckState.addUnit(name: String): CheckState {
    val known = book?.units?.firstOrNull { it.name.equals(name, ignoreCase = true) }
    val unit = known ?: EditUnit(id = null, name = name.lowercase())
    return change { copy(unit = unit, noUnit = false) }
        .copy(book = if (known == null) book?.copy(units = book.units + unit) else book)
}

/** Lines that become proper ingredients rather than text. */
internal val CheckState.matchedCount: Int get() = lines.count { !it.removed && !it.asText && !it.needsCheck }

/** The draft with the checked ingredients in it. Keys stay, so step links and sections survive. */
internal fun EditableRecipe.withChecked(check: CheckState): EditableRecipe {
    val removed = check.lines.filter { it.removed }.map { it.key }.toSet()
    val kept = check.lines.filterNot { it.removed }
    val aliases = kept.mapNotNull { line ->
        val name = line.standsInFor?.takeIf { line.remember && !line.asText && !line.needsCheck }
        val foodId = line.food?.id
        if (name != null && foodId != null) FoodAlias(foodId, name) else null
    }
    val byKey = kept.associateBy { it.key }
    return copy(
        ingredients = when (check.mode) {
            ParseMode.Paste -> ingredients + kept.map { it.toItem() }
            ParseMode.Match -> ingredients.filterNot { it.key in removed }.map { row ->
                val line = byKey[row.key]
                // Kept as text, the row stays exactly as it was.
                if (row !is EditIngredient.Item || line == null || line.asText || line.needsCheck) row else line.toItem()
            }
        },
        steps = if (removed.isEmpty()) steps else steps.map { it.copy(linkedKeys = it.linkedKeys - removed) },
        foodAliases = (foodAliases + aliases).distinct(),
    )
}
