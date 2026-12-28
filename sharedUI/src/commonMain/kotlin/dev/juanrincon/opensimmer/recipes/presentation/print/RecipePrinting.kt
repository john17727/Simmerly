package dev.juanrincon.opensimmer.recipes.presentation.print

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import coil3.Image
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult

/**
 * Hands a recipe to the system's print dialog, where the printer, the paper and saving as a PDF
 * are chosen. Returns false if it couldn't be printed; cancelling is not a failure.
 */
@Composable
internal expect fun rememberPrintRecipe(): suspend (RecipePrintout) -> Boolean

/** Ctrl P, or ⌘P on a Mac, wherever the focus is. Desktop only. */
@Composable
internal expect fun PrintShortcut(enabled: Boolean, onPrint: () -> Unit)

/** Asks for a picture that can be drawn outside the screen. */
internal expect fun ImageRequest.Builder.drawableOffScreen(): ImageRequest.Builder

internal expect fun Image.toPrintableBitmap(): ImageBitmap

/** The recipe's photo, from the cache or the server. Null if neither has it. */
internal suspend fun loadPrintPhoto(context: PlatformContext, url: String): ImageBitmap? {
    val request = ImageRequest.Builder(context)
        .data(url)
        // Two inches wide at 300 dots per inch, with room for cropping.
        .size(900)
        .drawableOffScreen()
        .build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toPrintableBitmap()
}
