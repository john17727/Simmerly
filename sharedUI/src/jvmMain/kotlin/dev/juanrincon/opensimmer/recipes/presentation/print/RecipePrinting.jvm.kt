package dev.juanrincon.opensimmer.recipes.presentation.print

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.Image
import coil3.request.ImageRequest
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.event.KeyEvent
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.awt.print.PrinterException
import java.awt.print.PrinterJob
import kotlin.math.roundToInt

@Composable
internal actual fun rememberPrintRecipe(): suspend (RecipePrintout) -> Boolean = remember {
    { printout ->
        try {
            val job = PrinterJob.getPrinterJob()
            job.jobName = printout.document.title
            job.setPrintable(RecipePrintable(printout), job.validatePage(job.defaultPage().withoutMargins()))
            // The dialog belongs on the UI thread, which this is called on; the pages don't.
            if (job.printDialog()) withContext(Dispatchers.IO) { job.print() }
            true
        } catch (_: PrinterException) {
            false
        }
    }
}

@Composable
internal actual fun PrintShortcut(enabled: Boolean, onPrint: () -> Unit) {
    val print by rememberUpdatedState(onPrint)
    if (!enabled) return
    DisposableEffect(Unit) {
        val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        val dispatcher = KeyEventDispatcher { event ->
            val pressed = event.id == KeyEvent.KEY_PRESSED && event.keyCode == KeyEvent.VK_P &&
                event.modifiersEx == Toolkit.getDefaultToolkit().menuShortcutKeyMaskEx
            if (pressed) print()
            pressed
        }
        manager.addKeyEventDispatcher(dispatcher)
        onDispose { manager.removeKeyEventDispatcher(dispatcher) }
    }
}

internal actual fun ImageRequest.Builder.drawableOffScreen(): ImageRequest.Builder = this

internal actual fun Image.toPrintableBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()

/** The page has its own margins, wide enough for any printer. Java's default ones would cut into it. */
private fun PageFormat.withoutMargins() = apply { paper = paper.apply { setImageableArea(0.0, 0.0, width, height) } }

/**
 * Draws the pages as 300 dpi pictures: Java can't be handed Compose's text as text. The paper picked
 * in the dialog arrives with each page, so the recipe is laid out for it here.
 */
internal class RecipePrintable(private val printout: RecipePrintout) : Printable {
    private var layout: PrintLayout? = null
    private var layoutSize: Pair<Double, Double>? = null

    // Java asks for every page at least twice.
    private var drawn: Pair<Int, BufferedImage>? = null

    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        val size = format.width to format.height
        if (size != layoutSize) {
            layout = printout.layout(format.width.toUnits(PRINT_UNITS_PER_INCH), format.height.toUnits(PRINT_UNITS_PER_INCH))
            layoutSize = size
            drawn = null
        }
        val pages = layout ?: return Printable.NO_SUCH_PAGE
        if (pageIndex >= pages.pageCount) return Printable.NO_SUCH_PAGE
        val image = drawn?.takeIf { it.first == pageIndex }?.second
            ?: pages.picture(pageIndex, format).also { drawn = pageIndex to it }
        (graphics as Graphics2D).apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            drawImage(image, AffineTransform.getScaleInstance(format.width / image.width, format.height / image.height), null)
        }
        return Printable.PAGE_EXISTS
    }

    private fun PrintLayout.picture(index: Int, format: PageFormat): BufferedImage {
        val bitmap = ImageBitmap(format.width.toUnits(PRINTER_DPI).roundToInt(), format.height.toUnits(PRINTER_DPI).roundToInt())
        val size = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), size) { drawPage(index) }
        return bitmap.toAwtImage()
    }

    /** From points, 72 to an inch. */
    private fun Double.toUnits(perInch: Float): Float = (this * perInch / 72).toFloat()

    private companion object {
        const val PRINTER_DPI = 300f
    }
}
