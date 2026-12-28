package dev.juanrincon.opensimmer.recipes.edit.domain

import kotlinx.coroutines.flow.Flow

/** Mealie's ways of splitting an ingredient line, by the name its API uses. */
enum class IngredientReader(val apiName: String) {
    /** Built into the server; best in English. */
    Standard("nlp"),

    /** Built into the server; any language, but misses more. */
    Simple("brute"),

    /** The AI provider the group set up. */
    Ai("openai"),
}

/** The reader used last on this device; before any choice, the one that suits the device's language. */
interface IngredientReaderPreference {
    fun observe(): Flow<IngredientReader>
    suspend fun set(reader: IngredientReader)

    /** The reader for the device's language, for when AI was chosen but is no longer set up. */
    val default: IngredientReader
}

/** A food on the server and how many recipes use it. */
data class KnownFood(val food: EditFood, val recipeCount: Int = 0)

/** Every food and unit on the server, to match names against. */
data class FoodBook(val foods: List<KnownFood>, val units: List<EditUnit>)

/** What the server made of some lines. [book] is null when the foods couldn't be loaded. */
data class IngredientReading(val lines: List<ReadLine>, val book: FoodBook?)

/** One line as the server split it. A food or unit without an id is one the server doesn't have. */
data class ReadLine(
    val confidence: Double?,
    val quantity: String,
    val unit: EditUnit?,
    val food: EditFood?,
    val note: String,
    val substitutions: List<EditSubstitution> = emptyList(),
)

/** A line to read. [key] is the ingredient it came from, or a new one for a pasted line. */
data class CheckSource(val key: String, val text: String)

/** Under this average confidence a line needs a look; Mealie's own threshold. */
const val SURE_CONFIDENCE = 0.85

/** One ingredient being checked: what was read, and what the user made of it. */
data class CheckLine(
    val key: String,
    /** The line as it was typed or imported; what "Keep as text" keeps. */
    val input: String,
    val confidence: Double? = null,
    /** Whether it needed a look when read. Stays true once checked, so it keeps its place. */
    val flagged: Boolean = false,
    val quantity: String = "",
    val unit: EditUnit? = null,
    val food: EditFood? = null,
    val note: String = "",
    val substitutions: List<EditSubstitution> = emptyList(),
    /** The food or unit that was read but isn't on the server. */
    val missingFood: String? = null,
    val missingUnit: String? = null,
    /** The user said this has no unit, which settles a [missingUnit]. */
    val noUnit: Boolean = false,
    /** "Next time, read [missingFood] as [food]". */
    val remember: Boolean = false,
    val asText: Boolean = false,
    val removed: Boolean = false,
    /** The user went through it. */
    val done: Boolean = false,
) {
    val foodIsMissing: Boolean get() = missingFood != null && food == null
    val unitIsMissing: Boolean get() = missingUnit != null && unit == null && !noUnit

    /** A new food or unit still needs a decision. */
    val isUnsettled: Boolean get() = foodIsMissing || unitIsMissing

    val needsCheck: Boolean get() = flagged && !done && !asText && !removed

    val isUnsure: Boolean get() = confidence == null || confidence < SURE_CONFIDENCE

    /** The unknown name an existing food was picked for, which the server can be taught. */
    val standsInFor: String?
        get() = missingFood?.takeIf { food?.id != null && stems(it) != stems(food.name) }

    /** Words of [standsInFor] the picked food doesn't cover and the note doesn't have yet. */
    val leftover: String?
        get() {
            val covered = stems(food?.name.orEmpty()) + stems(food?.pluralName.orEmpty()) + stems(note)
            return standsInFor?.words()?.filterNot { stem(it) in covered }?.joinToString(" ")?.ifEmpty { null }
        }

    /** The ingredient this becomes, or its text when it's kept as text or still needs a look. */
    fun toItem(): EditIngredient.Item = when {
        asText || needsCheck -> EditIngredient.Item(key = key, raw = input)
        // Nothing but words is what Mealie calls plain text.
        food == null && unit == null && quantity.isBlank() -> EditIngredient.Item(key = key, raw = note.ifBlank { input })
        else -> EditIngredient.Item(
            key = key, quantity = quantity, unit = unit, food = food, note = note,
            substitutions = substitutions.cleaned(food),
        )
    }

    /** What the line will read as, with the unknown names filled in. */
    fun preview(): EditIngredient.Item = EditIngredient.Item(
        key = key,
        quantity = quantity,
        unit = unit ?: missingUnit?.takeIf { unitIsMissing }?.let { EditUnit(id = null, name = it) },
        food = food ?: missingFood?.let { EditFood(id = null, name = it) },
        note = note,
        substitutions = substitutions,
    )
}

/** Starts a line from what was read. [wasFlagged] keeps a reread line among the ones to check. */
fun CheckSource.toLine(read: ReadLine, wasFlagged: Boolean = false): CheckLine {
    val line = CheckLine(
        key = key,
        input = text,
        confidence = read.confidence,
        quantity = read.quantity,
        unit = read.unit?.takeIf { it.id != null },
        food = read.food?.takeIf { it.id != null },
        note = read.note,
        substitutions = read.substitutions.cleaned(read.food),
        missingFood = read.food?.takeIf { it.id == null }?.name,
        missingUnit = read.unit?.takeIf { it.id == null }?.name,
    )
    return line.copy(flagged = wasFlagged || line.isUnsure || line.isUnsettled || line.food == null)
}

/** The next line to check after [index], going round to the start; null when none is left. */
fun List<CheckLine>.nextToCheck(index: Int): Int? {
    val open = indices.filter { it != index && this[it].needsCheck }
    return open.firstOrNull { it > index } ?: open.firstOrNull()
}

// region Matching names

private fun String.words(): List<String> =
    map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }

/** Close enough to compare singular with plural: "Tomatoes" and "tomato", "berries" and "berry". */
private fun stem(word: String): String {
    val w = word.lowercase()
    return when {
        w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
        w.length > 4 && w.endsWith("oes") -> w.dropLast(2)
        w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }
}

private fun stems(text: String): Set<String> = text.words().mapTo(mutableSetOf(), ::stem)

/** Foods sharing a word with [name], the most alike first. */
fun List<KnownFood>.closestTo(name: String): List<KnownFood> {
    val wanted = name.words().filter { it.length > 2 }.mapTo(mutableSetOf(), ::stem)
    if (wanted.isEmpty()) return emptyList()
    return mapNotNull { known ->
        val own = stems(known.food.name)
        val shared = own.count { it in wanted }
        if (shared == 0) null else Triple(known, shared, own.size - shared)
    }.sortedWith(
        compareByDescending<Triple<KnownFood, Int, Int>> { it.second }.thenBy { it.third }.thenBy { it.first.food.name.lowercase() }
    ).map { it.first }
}

/**
 * The food to offer in one tap for an unknown [name]: one [name] says in full, "Chicken breast"
 * for "boneless skinless chicken breasts". "White rice" is no answer to "white wine".
 */
fun List<KnownFood>.suggestionFor(name: String): KnownFood? {
    val words = name.words().map(::stem)
    return filter { known -> stems(known.food.name).let { own -> own.isNotEmpty() && words.containsAll(own) } }
        // In "salt free butter" the last word is the food.
        .maxWithOrNull(compareBy({ stems(it.food.name).size }, { known -> stems(known.food.name).maxOf { words.lastIndexOf(it) } }))
}

/** What a food picker lists: the [closest] matches first, then the [others]. */
data class FoodChoices(val closest: List<KnownFood>, val others: List<KnownFood>)

/** The choices for [query], or for the name that was read ([wanted]) while nothing is typed. */
fun List<KnownFood>.choices(query: String, wanted: String, except: List<EditFood> = emptyList()): FoodChoices {
    val offered = filterNot { known -> except.any { it.sameAs(known.food) } }.sortedBy { it.food.name.lowercase() }
    val q = query.trim()
    if (q.isNotEmpty()) {
        return FoodChoices(emptyList(), offered.filter { it.food.name.contains(q, true) || it.food.pluralName?.contains(q, true) == true })
    }
    val closest = offered.closestTo(wanted)
    return FoodChoices(closest, offered - closest.toSet())
}

fun EditFood.sameAs(other: EditFood): Boolean =
    if (id != null && other.id != null) id == other.id else name.trim().equals(other.name.trim(), ignoreCase = true)

// endregion

// region Substitutions

/** The foods a substitution picker leaves out: the ingredient's own, and the other substitutions'. */
fun List<EditSubstitution>.takenFoods(own: EditFood?, index: Int): List<EditFood> =
    listOfNotNull(own) + filterIndexed { i, _ -> i != index }.mapNotNull { it.food }

/** Sets the food at [index]. Its note goes when the food now says the same thing. */
fun List<EditSubstitution>.withFood(index: Int, food: EditFood?): List<EditSubstitution> = mapIndexed { i, sub ->
    if (i != index) return@mapIndexed sub
    val said = food != null && (stems(food.name) + stems(food.pluralName.orEmpty())).containsAll(stems(sub.note))
    EditSubstitution(food, if (said) "" else sub.note)
}

fun List<EditSubstitution>.withNote(index: Int, note: String): List<EditSubstitution> =
    mapIndexed { i, sub -> if (i == index) sub.copy(note = note) else sub }

/** Without empty rows, repeated foods or the ingredient's [own] food. */
fun List<EditSubstitution>.cleaned(own: EditFood?): List<EditSubstitution> {
    val seen = listOfNotNull(own).toMutableList()
    return mapNotNull { sub ->
        val food = sub.food?.takeIf { f -> seen.none { it.sameAs(f) } }
        if (food != null) seen += food
        // A repeat with a note of its own still says something.
        EditSubstitution(food, sub.note.trim()).takeIf { it.food != null || it.note.isNotEmpty() }
    }
}

// endregion
