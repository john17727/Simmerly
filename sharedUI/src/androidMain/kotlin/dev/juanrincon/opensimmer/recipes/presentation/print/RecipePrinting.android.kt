package dev.juanrincon.opensimmer.recipes.presentation.print

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.Image
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.FileOutputStream

@Composable
internal actual fun rememberPrintRecipe(): suspend (RecipePrintout) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { printout ->
            // Printing needs the activity itself, not a wrapper around it.
            val manager = context.activity()?.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            manager != null && runCatching {
                manager.print(printout.document.title, RecipePrintAdapter(printout), null)
            }.isSuccess
        }
    }
}

@Composable
internal actual fun PrintShortcut(enabled: Boolean, onPrint: () -> Unit) = Unit

// A PDF can't hold a picture that lives in graphics memory.
internal actual fun ImageRequest.Builder.drawableOffScreen(): ImageRequest.Builder = allowHardware(false)

internal actual fun Image.toPrintableBitmap(): ImageBitmap = toBitmap().asImageBitmap()

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** Lays the recipe out again for each paper size picked, and writes it as a PDF with real text. */
private class RecipePrintAdapter(private val printout: RecipePrintout) : PrintDocumentAdapter() {
    private var layout: PrintLayout? = null
    private var paper = PrintAttributes.MediaSize.UNKNOWN_PORTRAIT

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) return callback.onLayoutCancelled()
        val newPaper = newAttributes.mediaSize ?: PrintAttributes.MediaSize.ISO_A4
        val changed = layout == null || newPaper != paper
        val pages = if (changed) {
            printout.layout(newPaper.widthMils.toUnits(PRINT_UNITS_PER_INCH), newPaper.heightMils.toUnits(PRINT_UNITS_PER_INCH))
        } else {
            layout!!
        }
        layout = pages
        paper = newPaper
        val info = PrintDocumentInfo.Builder("${printout.document.title.toFileName(ifEmpty = printout.labels.untitled)}.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pages.pageCount)
            .build()
        callback.onLayoutFinished(info, changed)
    }

    override fun onWrite(
        ranges: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        val pages = layout ?: return callback.onWriteFailed(null)
        val pdf = PdfDocument()
        try {
            for (index in 0 until pages.pageCount) {
                if (cancellationSignal?.isCanceled == true) return callback.onWriteCancelled()
                if (ranges.none { index in it.start..it.end }) continue
                pdf.addPage(pages, index)
            }
            FileOutputStream(destination.fileDescriptor).use(pdf::writeTo)
            callback.onWriteFinished(ranges)
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        } finally {
            pdf.close()
        }
    }

    private fun PdfDocument.addPage(pages: PrintLayout, index: Int) {
        val width = paper.widthMils.toUnits(POINTS_PER_INCH)
        val height = paper.heightMils.toUnits(POINTS_PER_INCH)
        val page = startPage(PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), index + 1).create())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(page.canvas), Size(width, height)) {
            pages.run { drawPage(index) }
        }
        finishPage(page)
    }

    /** Thousandths of an inch. */
    private fun Int.toUnits(perInch: Float): Float = this * perInch / 1000f

    private fun String.toFileName(ifEmpty: String): String = map { if (it in "/\\:*?\"<>|") ' ' else it }.joinToString("").trim().ifEmpty { ifEmpty }

    private companion object {
        const val POINTS_PER_INCH = 72f
    }
}
