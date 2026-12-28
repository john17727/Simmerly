package dev.juanrincon.opensimmer.recipes.share.presentation

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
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
fun RecipeDetailUi.shareText(parts: ShareParts, format: AmountFormat): UiText {
    val lines = mutableListOf(plainTitle.asUiText())
    listOfNotNull(
        formattedServings.takeIf { servings > 0.0 },
        totalTime?.takeIf { it.isNotBlank() }?.asUiText(),
    ).takeIf { it.isNotEmpty() }?.let { lines += it.joined(" · ") }

    if (parts.ingredients && ingredients.isNotEmpty()) {
        lines += listOf(BLANK, uiText(StringKey.ShareTextIngredients))
        ingredientSections.forEachIndexed { index, section ->
            section.title?.let { title ->
                if (index > 0) lines += BLANK
                lines += title.toMessageText().asUiText()
            }
            section.ingredients.forEach { lines += listOf("•".asUiText(), it.plainLine(format)).joined(" ") }
        }
    }
    if (parts.steps && instructions.isNotEmpty()) {
        lines += listOf(BLANK, uiText(StringKey.ShareTextSteps))
        instructions.forEachIndexed { index, step ->
            step.title?.takeIf { it.isNotBlank() }?.let { title ->
                if (index > 0) lines += BLANK
                lines += title.toMessageText().asUiText()
            }
            lines += "${index + 1}. ${step.plainLine()}".asUiText()
        }
    }
    if (parts.originalLink && !link.isNullOrBlank()) lines += listOf(BLANK, uiText(StringKey.ShareTextOriginal, link))
    return lines.joined("\n")
}

private val BLANK = UiText.Dynamic("")

/** [RecipeDetailUi.title] as a plain string. A recipe's title is always its own text, never a resource. */
val RecipeDetailUi.plainTitle: String get() = (title as? UiText.Dynamic)?.text.orEmpty()

/** "1½ cups water, warm; or milk", all on one line. */
internal fun IngredientUi.plainLine(format: AmountFormat): UiText =
    listOfNotNull(plainAmountAndName(format).asUiText(), substitutionText).joined("; ")

/** [plainLine] without what may replace the ingredient. */
internal fun IngredientUi.plainAmountAndName(format: AmountFormat): String {
    val name = when {
        food == null -> plainDisplay
        // As with the amounts, no amount reads as "some": plural.
        (quantity ?: 2.0) > 1.0 -> food.pluralName ?: food.name
        else -> food.name
    }
    val main = listOfNotNull(formattedQuantity(format), name).filter { it.isNotBlank() }.joinToString(" ")
    // A line that was never matched to a food already carries its own note.
    val note = plainNote?.trim()?.takeIf { it.isNotEmpty() && it !in main }
    return listOf(main, note.orEmpty()).filter { it.isNotBlank() }.joinToString(", ").replace('\n', ' ')
}

/** "Make the sauce. Melt the butter…" */
internal fun InstructionUi.plainLine(): String {
    val body = text.toMessageText()
    val heading = ownSummary?.toMessageText() ?: return body
    val end = if (heading.lastOrNull() in listOf('.', '!', '?', ':')) "" else "."
    return "$heading$end $body".trim()
}

/** Opens a new message with [body] in the person's mail app. */
fun emailUri(subject: String, body: String): String =
    "mailto:?subject=${subject.encodeURLParameter()}&body=${body.encodeURLParameter()}"
