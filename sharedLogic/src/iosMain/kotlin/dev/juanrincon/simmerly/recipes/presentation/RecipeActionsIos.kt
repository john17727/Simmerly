package dev.juanrincon.simmerly.recipes.presentation

import dev.juanrincon.simmerly.core.presentation.UiText
import dev.juanrincon.simmerly.di.simmerlyKoin
import dev.juanrincon.simmerly.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.simmerly.recipes.print.PrintBlock
import dev.juanrincon.simmerly.recipes.print.PrintDocument
import dev.juanrincon.simmerly.recipes.print.PrintPage
import dev.juanrincon.simmerly.recipes.print.hasPhoto
import dev.juanrincon.simmerly.recipes.print.paginate
import dev.juanrincon.simmerly.recipes.print.printDocument
import dev.juanrincon.simmerly.recipes.share.presentation.ShareParts
import dev.juanrincon.simmerly.recipes.share.presentation.shareText
import dev.juanrincon.simmerly.settings.domain.AmountFormat
import dev.juanrincon.simmerly.settings.domain.SettingsRepository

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

    suspend fun setPrintPhoto(value: Boolean) = simmerlyKoin.koin.get<SettingsRepository>().setPrintPhoto(value)
}
