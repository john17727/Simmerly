package dev.juanrincon.opensimmer.recipes.edit.data

import dev.juanrincon.opensimmer.recipes.domain.parseDurations
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditNote
import dev.juanrincon.opensimmer.recipes.edit.domain.EditOrganizer
import dev.juanrincon.opensimmer.recipes.edit.domain.EditStep
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import dev.juanrincon.opensimmer.recipes.edit.domain.cleaned
import dev.juanrincon.opensimmer.recipes.edit.domain.parseQuantity
import kotlin.time.Duration
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Builds the body for `PUT /api/recipes/{slug}`, which replaces the whole recipe.
 *
 * It starts from [server], the recipe exactly as the server just sent it, and writes only the parts
 * the user changed ([original] → [draft]). Everything else, including fields this app doesn't
 * know about (extras, linked recipes, step note references…), goes back untouched.
 * Ingredients merge by `referenceId` and steps by `id`, so their unknown fields survive too.
 *
 * Every organizer, unit and food in [draft] must have an id by now: new ones are created first.
 */
internal fun mergeRecipeJson(server: JsonObject, original: EditableRecipe, draft: EditableRecipe): JsonObject {
    val out = server.toMutableMap()
    fun changed(get: EditableRecipe.() -> Any?) = original.get() != draft.get()

    if (changed { name }) out["name"] = JsonPrimitive(draft.name.trim())
    if (changed { description }) out["description"] = JsonPrimitive(draft.description)
    if (changed { servings }) out["recipeServings"] = JsonPrimitive(draft.servings.toDouble())
    if (changed { yieldQuantity }) out["recipeYieldQuantity"] = JsonPrimitive(parseQuantity(draft.yieldQuantity) ?: 0.0)
    if (changed { yieldText }) out["recipeYield"] = JsonPrimitive(draft.yieldText.trim())
    if (changed { originalUrl }) out["orgURL"] = draft.originalUrl.trim().ifEmpty { null }.toJson()

    if (changed { prepTime }) putTime(out, "prepTime", draft.prepTime)
    if (changed { cookTime }) putTime(out, "performTime", draft.cookTime)
    val totalInputsChanged = changed { totalTime } || (draft.totalTime.isBlank() && (changed { prepTime } || changed { cookTime }))
    if (totalInputsChanged) {
        if (draft.totalTime.isNotBlank()) {
            putTime(out, "totalTime", draft.totalTime)
        } else {
            // Empty Total means prep plus cook.
            val sum = seconds(draft.prepTime) + seconds(draft.cookTime)
            out["totalTime"] = (if (sum > 0) formatSeconds(sum) else null).toJson()
            out["totalTimeSeconds"] = (if (sum > 0) sum else null).toJson()
        }
    }

    if (changed { categories }) out["recipeCategory"] = mergeOrganizers(server["recipeCategory"], draft.categories)
    if (changed { tags }) out["tags"] = mergeOrganizers(server["tags"], draft.tags)
    if (changed { tools }) out["tools"] = mergeOrganizers(server["tools"], draft.tools)

    if (changed { ingredients }) out["recipeIngredient"] = mergeIngredients(server["recipeIngredient"], original.items, draft.ingredients)
    if (changed { steps }) out["recipeInstructions"] = mergeSteps(server["recipeInstructions"], original.steps, draft.steps)
    if (changed { nutrition }) out["nutrition"] = mergeNutrition(server["nutrition"], draft.nutrition)
    if (changed { notes }) out["notes"] = mergeNotes(server["notes"], draft.notes)
    return JsonObject(out)
}

private fun String?.toJson(): JsonElement = this?.let(::JsonPrimitive) ?: JsonNull
private fun Int?.toJson(): JsonElement = this?.let(::JsonPrimitive) ?: JsonNull

private fun putTime(out: MutableMap<String, JsonElement>, key: String, text: String) {
    val trimmed = text.trim()
    out[key] = trimmed.ifEmpty { null }.toJson()
    out["${key}Seconds"] = seconds(trimmed).takeIf { it > 0 }.toJson()
}

private fun seconds(text: String): Int =
    parseDurations(text).fold(Duration.ZERO) { acc, d -> acc + d.duration }.inWholeSeconds.toInt()

/** "40 min", "1 hr 10 min", "2 hr". */
internal fun formatSeconds(total: Int): String {
    val minutes = total / 60
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h hr"
        else -> "$h hr $m min"
    }
}

private fun JsonElement?.objects(): List<JsonObject> =
    (this as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

/** Keeps the server's object for organizers that stay, so slug and group id go back as they were. */
private fun mergeOrganizers(server: JsonElement?, list: List<EditOrganizer>): JsonArray {
    val byId = server.objects().associateBy { it.string("id") }
    return JsonArray(
        list.map { o ->
            byId[o.id] ?: buildJsonObject {
                put("id", o.id)
                put("name", o.name)
            }
        }
    )
}

/**
 * Folds section rows back onto the first item under them as its `title`. A section with nothing
 * under it is dropped: Mealie has nowhere to keep it.
 */
private fun mergeIngredients(
    server: JsonElement?,
    original: List<EditIngredient.Item>,
    rows: List<EditIngredient>,
): JsonArray {
    val originalSubstitutions = original.associate { it.key to it.substitutions }
    val byRef = server.objects().associateBy { it.string("referenceId") }
    val result = mutableListOf<JsonObject>()
    var pendingTitle: String? = null
    for (row in rows) {
        when (row) {
            is EditIngredient.Section -> pendingTitle = row.title.trim()
            is EditIngredient.Item -> {
                val base = byRef[row.key]
                result += ingredientJson(base, row, title = pendingTitle).let { json ->
                    // Only when known and changed: a draft or cached copy from before the app read
                    // substitutions doesn't know the server's, and must not erase them.
                    val list = row.substitutions
                    if (list == null || list == originalSubstitutions[row.key]) json
                    else JsonObject(json + ("substitutions" to substitutionsJson(base?.get("substitutions"), list.cleaned(row.food))))
                }
                pendingTitle = null
            }
        }
    }
    return JsonArray(result)
}

private fun ingredientJson(base: JsonObject?, item: EditIngredient.Item, title: String?): JsonObject {
    val out = base?.toMutableMap() ?: mutableMapOf()
    out["referenceId"] = JsonPrimitive(item.key)
    out["title"] = title?.ifEmpty { null }.toJson()
    if (item.food == null && item.raw.isNotBlank()) {
        // Plain text: the whole line lives in the note.
        out["quantity"] = JsonPrimitive(0.0)
        out["unit"] = JsonNull
        out["food"] = JsonNull
        out["note"] = JsonPrimitive(item.raw.trim())
        out["originalText"] = out["originalText"] ?: JsonPrimitive(item.raw.trim())
    } else {
        out["quantity"] = JsonPrimitive(parseQuantity(item.quantity) ?: 0.0)
        out["unit"] = item.unit?.let { unitJson(base?.get("unit"), it) } ?: JsonNull
        out["food"] = item.food?.let { foodJson(base?.get("food"), it) } ?: JsonNull
        out["note"] = JsonPrimitive(item.note.trim())
    }
    // Mealie works the display line out again on save; ours is only a preview.
    out.remove("display")
    return JsonObject(out)
}

private fun substitutionsJson(base: JsonElement?, list: List<EditSubstitution>): JsonArray {
    val existing = base.objects()
    return JsonArray(
        list.map { sub ->
            existing.firstOrNull { it.string("substituteFoodId") == sub.food?.id && it.string("note").orEmpty() == sub.note }
                ?: buildJsonObject {
                    put("substituteFoodId", sub.food?.id)
                    put("note", sub.note.ifEmpty { null })
                }
        }
    )
}

private fun unitJson(base: JsonElement?, unit: EditUnit): JsonObject {
    val existing = base as? JsonObject
    if (existing != null && existing.string("id") == unit.id) return existing
    return buildJsonObject {
        put("id", unit.id)
        put("name", unit.name)
        unit.pluralName?.let { put("pluralName", it) }
        put("abbreviation", unit.abbreviation)
        unit.pluralAbbreviation?.let { put("pluralAbbreviation", it) }
        put("useAbbreviation", unit.useAbbreviation)
    }
}

private fun foodJson(base: JsonElement?, food: EditFood): JsonObject {
    val existing = base as? JsonObject
    if (existing != null && existing.string("id") == food.id) return existing
    return buildJsonObject {
        put("id", food.id)
        put("name", food.name)
        food.pluralName?.let { put("pluralName", it) }
    }
}

private fun mergeSteps(server: JsonElement?, original: List<EditStep>, steps: List<EditStep>): JsonArray {
    val byId = server.objects().associateBy { it.string("id") }
    val originalSummaries = original.associate { it.key to it.summary }
    return JsonArray(
        steps.map { step ->
            val out = step.id?.let { byId[it] }?.toMutableMap() ?: mutableMapOf()
            step.id?.let { out["id"] = JsonPrimitive(it) }
            out["title"] = JsonPrimitive(step.title.trim())
            out["text"] = JsonPrimitive(step.text)
            out["ingredientReferences"] = JsonArray(
                step.linkedKeys.map { buildJsonObject { put("referenceId", it) } }
            )
            out["durationSeconds"] = (if (step.timerMinutes > 0) step.timerMinutes * 60 else null).toJson()
            // Only when changed: a draft stored before the editor had step titles doesn't know the
            // server's, and must not blank them.
            if ("summary" !in out || step.summary != originalSummaries[step.key].orEmpty()) {
                out["summary"] = JsonPrimitive(step.summary.trim())
            }
            JsonObject(out)
        }
    )
}

private fun mergeNutrition(server: JsonElement?, values: Map<Nutrient, String>): JsonObject {
    val out = (server as? JsonObject)?.toMutableMap() ?: mutableMapOf()
    Nutrient.entries.forEach { n -> out[n.apiKey] = values[n]?.trim()?.ifEmpty { null }.toJson() }
    return JsonObject(out)
}

/** Notes have no id the app tracks, so they merge by position, keeping each one's referenceId. */
private fun mergeNotes(server: JsonElement?, notes: List<EditNote>): JsonArray {
    val existing = server.objects()
    return JsonArray(
        notes.mapIndexed { i, note ->
            val out = existing.getOrNull(i)?.toMutableMap() ?: mutableMapOf()
            out["title"] = JsonPrimitive(note.title.trim())
            out["text"] = JsonPrimitive(note.text)
            JsonObject(out)
        }
    )
}

/** The `dateUpdated` and `slug` of a recipe body, as the conflict check and image upload need them. */
internal val JsonObject.dateUpdated: String? get() = (this["dateUpdated"] as? JsonPrimitive)?.contentOrNull
internal val JsonObject.slug: String? get() = (this["slug"] as? JsonPrimitive)?.contentOrNull
