package dev.juanrincon.simmerly.recipes.share.presentation

import dev.juanrincon.simmerly.core.presentation.UiText
import dev.juanrincon.simmerly.recipes.domain.markdownToPlainText
import dev.juanrincon.simmerly.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.simmerly.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.simmerly.settings.domain.AmountFormat
import io.ktor.http.encodeURLParameter

/** What a recipe shared as text includes. The name and the servings are always there. */
data class ShareParts(
    val ingredients: Boolean = true,
    val steps: Boolean = true,
    val originalLink: Boolean = true,
)

private val BULLET = Regex("""^[ \t]*[-*+][ \t]+""", RegexOption.MULTILINE)

/** Without its markdown, which a messaging app would show as typed. Bullets stay, as "•". */
internal fun String.toMessageText(): String =
    // A bullet between other markers would be stripped with them, so it's swapped first.
    replace(BULLET, "• ").markdownToPlainText().trim()

/** The recipe as a message, with the servings it's scaled to. */
fun RecipeDetailUi.shareText(parts: ShareParts, format: AmountFormat): String {
    val lines = mutableListOf(plainTitle)
    listOfNotNull(
        formattedServings.takeIf { servings > 0.0 },
        totalTime?.takeIf { it.isNotBlank() },
    ).takeIf { it.isNotEmpty() }?.let { lines += it.joinToString(" · ") }

    if (parts.ingredients && ingredients.isNotEmpty()) {
        lines += listOf("", "INGREDIENTS")
        ingredientSections.forEachIndexed { index, section ->
            section.title?.let { title ->
                if (index > 0) lines += ""
                lines += title.toMessageText()
            }
            section.ingredients.forEach { lines += "• ${it.plainLine(format)}" }
        }
    }
    if (parts.steps && instructions.isNotEmpty()) {
        lines += listOf("", "STEPS")
        instructions.forEachIndexed { index, step ->
            step.title?.takeIf { it.isNotBlank() }?.let { title ->
                if (index > 0) lines += ""
                lines += title.toMessageText()
            }
            lines += "${index + 1}. ${step.plainLine()}"
        }
    }
    if (parts.originalLink && !link.isNullOrBlank()) lines += listOf("", "Original recipe: $link")
    return lines.joinToString("\n")
}

/** [RecipeDetailUi.title] as a plain string. A recipe's title is always its own text, never a resource. */
val RecipeDetailUi.plainTitle: String get() = (title as? UiText.Dynamic)?.text.orEmpty()

/** "1½ cups water, warm; or milk", all on one line. */
internal fun IngredientUi.plainLine(format: AmountFormat): String {
    val name = when {
        food == null -> plainDisplay
        // As with the amounts, no amount reads as "some": plural.
        (quantity ?: 2.0) > 1.0 -> food.pluralName ?: food.name
        else -> food.name
    }
    val main = listOfNotNull(formattedQuantity(format), name).filter { it.isNotBlank() }.joinToString(" ")
    // A line that was never matched to a food already carries its own note.
    val note = plainNote?.trim()?.takeIf { it.isNotEmpty() && it !in main }
    val withNote = listOf(main, note.orEmpty()).filter { it.isNotBlank() }.joinToString(", ")
    return listOfNotNull(withNote, substitutionText).joinToString("; ").replace('\n', ' ')
}

/** "Make the sauce. Melt the butter…" */
internal fun InstructionUi.plainLine(): String {
    val body = text.toMessageText()
    if (!hasOwnSummary) return body
    val heading = summary.toMessageText()
    val end = if (heading.lastOrNull() in listOf('.', '!', '?', ':')) "" else "."
    return "$heading$end $body".trim()
}

/** Opens a new message with [body] in the person's mail app. */
fun emailUri(subject: String, body: String): String =
    "mailto:?subject=${subject.encodeURLParameter()}&body=${body.encodeURLParameter()}"
