package dev.juanrincon.opensimmer.recipes.edit.domain

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.opensimmer.recipes.domain.model.toText
import kotlin.uuid.Uuid
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Everything the editor can change, as the user typed it. Nothing reaches the server until Save,
 * so this is also what the on-device draft stores. Text fields keep what was typed (quantities
 * like "1½", times like "1 hr 10 min"); they're read into numbers only when saving.
 */
@Serializable
data class EditableRecipe(
    val name: String = "",
    val description: String = "",
    val servings: Int = 0,
    val yieldQuantity: String = "",
    val yieldText: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val totalTime: String = "",
    val categories: List<EditOrganizer> = emptyList(),
    val tags: List<EditOrganizer> = emptyList(),
    val tools: List<EditOrganizer> = emptyList(),
    val originalUrl: String = "",
    val ingredients: List<EditIngredient> = emptyList(),
    val steps: List<EditStep> = emptyList(),
    val nutrition: Map<Nutrient, String> = emptyMap(),
    val notes: List<EditNote> = emptyList(),
    val photo: PhotoEdit = PhotoEdit.Keep,
    /** Other names to teach the server for foods it has, sent on Save. */
    val foodAliases: List<FoodAlias> = emptyList(),
) {
    val items: List<EditIngredient.Item> get() = ingredients.filterIsInstance<EditIngredient.Item>()

    /** Plain-text ingredients: no food, so they don't scale or group on shopping lists. */
    val plainTextCount: Int get() = items.count { it.isPlainText }
}

/** A category, tag or tool. [id] is null for one the user just made; it's created on Save. */
@Serializable
data class EditOrganizer(val id: String?, val name: String)

/** Which of the three organizer kinds. */
enum class OrganizerKind { Categories, Tags, Tools }

fun EditableRecipe.organizers(kind: OrganizerKind): List<EditOrganizer> = when (kind) {
    OrganizerKind.Categories -> categories
    OrganizerKind.Tags -> tags
    OrganizerKind.Tools -> tools
}

fun EditableRecipe.withOrganizers(kind: OrganizerKind, list: List<EditOrganizer>): EditableRecipe = when (kind) {
    OrganizerKind.Categories -> copy(categories = list)
    OrganizerKind.Tags -> copy(tags = list)
    OrganizerKind.Tools -> copy(tools = list)
}

/** A unit as the editor needs it: enough to write "2 tablespoons". [id] null = new, created on Save. */
@Serializable
data class EditUnit(
    val id: String?,
    val name: String,
    val pluralName: String? = null,
    val abbreviation: String = "",
    val pluralAbbreviation: String? = null,
    val useAbbreviation: Boolean = false,
)

/** A food. [id] null = new, created on Save. */
@Serializable
data class EditFood(val id: String?, val name: String, val pluralName: String? = null)

/** What an ingredient may be replaced with: a food, a note, or both. It has no amount of its own. */
@Serializable
data class EditSubstitution(val food: EditFood? = null, val note: String = "")

/** "or parsley, or your favorite soft herb", or null when there is nothing to show. */
fun List<EditSubstitution>.toText(): UiText? =
    map { IngredientSubstitution(it.food?.id, it.food?.name, it.note) }.toText()

/** [name] is another name for the food with [foodId], so the next line that uses it is matched. */
@Serializable
data class FoodAlias(val foodId: String, val name: String)

/**
 * A row in the ingredient list. Mealie has no section rows: a section is the title on the first
 * ingredient under it. The editor shows sections as their own rows and folds them back on Save.
 */
@Serializable
sealed interface EditIngredient {
    /** Stable across edits, for list keys and drag and drop. */
    val key: String

    @Serializable
    @SerialName("section")
    data class Section(override val key: String, val title: String) : EditIngredient

    /**
     * [key] is Mealie's `referenceId`, kept stable so step links survive. An item with no [food]
     * but [raw] text is plain text: Mealie stores that as the note alone.
     */
    @Serializable
    @SerialName("item")
    data class Item(
        override val key: String,
        val quantity: String = "",
        val unit: EditUnit? = null,
        val food: EditFood? = null,
        val note: String = "",
        val raw: String = "",
        /** The name of the recipe this ingredient stands for. It has no food, but isn't plain text. */
        val linkedRecipe: String? = null,
        /**
         * Null when they aren't known: a draft or cached recipe from before the app read them. Save
         * then leaves the server's alone, and the editor doesn't offer to change them.
         */
        val substitutions: List<EditSubstitution>? = null,
    ) : EditIngredient {
        val isPlainText: Boolean get() = food == null && linkedRecipe == null && raw.isNotBlank()

        val substitutionText: UiText? get() = if (isPlainText) null else substitutions?.toText()

        /** The row's main text. */
        val label: String
            get() = if (isPlainText) raw else food?.name ?: linkedRecipe?.ifBlank { null } ?: note.ifBlank { raw }
    }
}

/**
 * One step. [id] is Mealie's step id (null for a new step); [key] is stable for the UI.
 * [title] is the section heading shown above it, [summary] the step's own optional title (both
 * named as in Mealie). [linkedKeys] are ingredient keys (referenceIds)
 * cook mode shows with the step. [timerMinutes] 0 = no timer.
 */
@Serializable
data class EditStep(
    val key: String,
    val id: String? = null,
    val title: String = "",
    val summary: String = "",
    val text: String = "",
    val linkedKeys: List<String> = emptyList(),
    val timerMinutes: Int = 0,
    /**
     * Whether this step starts a section. Kept apart from [title] so the heading field stays open
     * while it's empty: a new one starts blank, and clearing it shouldn't take the field away.
     */
    val isSection: Boolean = title.isNotEmpty(),
)

/** A recipe note. [referenceId] is Mealie's, kept when the note already existed. */
@Serializable
data class EditNote(val key: String, val title: String = "", val text: String = "", val referenceId: String? = null)

/** The nutrition fields the editor shows, in the design's order, with Mealie's key and unit. */
@Serializable
enum class Nutrient(val apiKey: String, val unit: String) {
    Calories("calories", "kcal"),
    Protein("proteinContent", "g"),
    Carbohydrates("carbohydrateContent", "g"),
    Fat("fatContent", "g"),
    SaturatedFat("saturatedFatContent", "g"),
    UnsaturatedFat("unsaturatedFatContent", "g"),
    TransFat("transFatContent", "g"),
    Fiber("fiberContent", "g"),
    Sugar("sugarContent", "g"),
    Sodium("sodiumContent", "mg"),
    Cholesterol("cholesterolContent", "mg"),
}

/** What happens to the recipe photo on Save. */
@Serializable
sealed interface PhotoEdit {
    @Serializable
    @SerialName("keep")
    data object Keep : PhotoEdit

    /** A picked or taken picture, copied to app storage at [path] so it survives the app closing. */
    @Serializable
    @SerialName("file")
    data class File(val path: String, val extension: String) : PhotoEdit

    /** A picture link, or a page the server finds the main photo on. */
    @Serializable
    @SerialName("url")
    data class Url(val url: String) : PhotoEdit

    @Serializable
    @SerialName("remove")
    data object Remove : PhotoEdit
}

fun newEditKey(): String = Uuid.random().toString()
