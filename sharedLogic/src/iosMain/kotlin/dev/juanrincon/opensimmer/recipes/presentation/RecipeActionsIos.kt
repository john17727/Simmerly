package dev.juanrincon.opensimmer.recipes.presentation

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.di.openSimmerKoin
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.print.PrintBlock
import dev.juanrincon.opensimmer.recipes.print.PrintDocument
import dev.juanrincon.opensimmer.recipes.print.PrintPage
import dev.juanrincon.opensimmer.recipes.print.hasPhoto
import dev.juanrincon.opensimmer.recipes.print.paginate
import dev.juanrincon.opensimmer.recipes.print.printDocument
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareParts
import dev.juanrincon.opensimmer.recipes.share.presentation.shareText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository

/** Swift-side bridge for sharing and printing a recipe, whose Kotlin side is extension functions. */
@Suppress("unused") // Used from Swift
object RecipeActionsIos {
    fun text(recipe: RecipeDetailUi, parts: ShareParts, format: AmountFormat): UiText = recipe.shareText(parts, format)

    fun document(recipe: RecipeDetailUi, format: AmountFormat): PrintDocument = recipe.printDocument(format)

    fun hasPhoto(recipe: RecipeDetailUi): Boolean = recipe.hasPhoto

    fun pages(
        ingredients: List<PrintBlock>,
        mainNarrow: List<PrintBlock>,
        mainWide: List<PrintBlock>,
        firstPageHeight: Float,
        laterPageHeight: Float,
    ): List<PrintPage> = paginate(ingredients, mainNarrow, mainWide, firstPageHeight, laterPageHeight)

    suspend fun setPrintPhoto(value: Boolean) = openSimmerKoin.koin.get<SettingsRepository>().setPrintPhoto(value)
}
