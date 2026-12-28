package dev.juanrincon.opensimmer.recipes.print

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.core.utils.format
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.share.presentation.plainAmountAndName
import dev.juanrincon.opensimmer.recipes.share.presentation.plainTitle
import dev.juanrincon.opensimmer.recipes.share.presentation.toMessageText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat

/** What a printed recipe says, as plain text. Description and nutrition stay on the screen. */
data class PrintDocument(
    val title: String,
    /** "Serves 4", "Prep 10 min"… */
    val facts: List<PrintFact>,
    val ingredients: List<PrintIngredientSection>,
    val steps: List<PrintStep>,
    val notes: List<PrintNote>,
    /** Where the recipe comes from, without "https://". */
    val source: String?,
)

data class PrintFact(val label: UiText, val value: String)

data class PrintIngredientSection(val title: String?, val items: List<PrintIngredient>)

/** [amount] is printed in bold. Null when the line has none, or was never split into its parts. */
data class PrintIngredient(val amount: String?, val name: UiText)

data class PrintStep(
    val number: Int,
    /** The heading of the section this step starts. */
    val section: String?,
    /** "Make the sauce.", printed in bold before [text]. */
    val summary: String?,
    val text: String,
)

data class PrintNote(val title: String?, val text: String)

/** The recipe as it's printed, with the servings it's scaled to. */
fun RecipeDetailUi.printDocument(format: AmountFormat): PrintDocument = PrintDocument(
    title = plainTitle,
    facts = listOfNotNull(
        PrintFact(uiText(StringKey.PrintServes), servings.format(1)).takeIf { servings > 0.0 },
        fact(uiText(StringKey.PrintPrep), prepTime),
        fact(uiText(StringKey.PrintCook), performTime),
        fact(uiText(StringKey.PrintTotal), totalTime),
    ),
    ingredients = ingredientSections.map { section ->
        PrintIngredientSection(section.title?.toMessageText(), section.ingredients.map { it.printed(format) })
    },
    steps = instructions.mapIndexed { index, step ->
        PrintStep(
            number = index + 1,
            section = step.title?.toMessageText()?.takeIf { it.isNotEmpty() },
            summary = step.ownSummary?.toMessageText()?.asSentence(),
            text = step.text.toMessageText(),
        )
    },
    notes = notes.mapNotNull { note ->
        val title = note.title.toMessageText().asSentence()
        val text = note.text.toMessageText()
        PrintNote(title, text).takeIf { title != null || text.isNotEmpty() }
    },
    source = link?.trim()?.removePrefix("https://")?.removePrefix("http://")?.removePrefix("www.")
        ?.removeSuffix("/")?.takeIf { it.isNotEmpty() },
)

private fun fact(label: UiText, value: String?): PrintFact? =
    value?.takeIf { it.isNotBlank() }?.let { PrintFact(label, it) }

private fun IngredientUi.printed(format: AmountFormat): PrintIngredient {
    val line = plainAmountAndName(format)
    val amount = formattedQuantity(format)?.takeIf { it.isNotBlank() && line.startsWith(it) }
    val name = if (amount == null) line else line.removePrefix(amount).trimStart()
    return PrintIngredient(amount, listOfNotNull(name.asUiText(), substitutionText).joined("; "))
}

private fun String.asSentence(): String? = when {
    isBlank() -> null
    last() in ".!?:" -> this
    else -> "$this."
}

/** Whether there is a photo to print. Mealie gives a recipe's photo a key; without one there is no photo. */
val RecipeDetailUi.hasPhoto: Boolean get() = "?version=" in image
