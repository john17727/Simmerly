package dev.juanrincon.opensimmer.recipes.presentation.print

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.print.PrintBlock
import dev.juanrincon.opensimmer.recipes.print.PrintDocument
import dev.juanrincon.opensimmer.recipes.print.PrintPage
import dev.juanrincon.opensimmer.recipes.print.PrintSlice
import dev.juanrincon.opensimmer.recipes.print.paginate
import dev.juanrincon.opensimmer.theme.dmSansVariableFontFamily
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.print_ingredients
import opensimmer.shared.generated.resources.print_ingredients_continued
import opensimmer.shared.generated.resources.print_ingredients_notes_continued
import opensimmer.shared.generated.resources.print_ingredients_steps_continued
import opensimmer.shared.generated.resources.print_notes
import opensimmer.shared.generated.resources.print_notes_continued
import opensimmer.shared.generated.resources.print_page_number
import opensimmer.shared.generated.resources.print_steps
import opensimmer.shared.generated.resources.print_steps_continued
import opensimmer.shared.generated.resources.print_untitled

/** Units per inch of everything measured here. */
internal const val PRINT_UNITS_PER_INCH = 96f

/**
 * A recipe ready to print, on whatever paper the printer turns out to have. The preview and the
 * printer draw with the same code, always in black on white.
 */
class RecipePrintout internal constructor(
    val document: PrintDocument,
    private val photo: ImageBitmap?,
    internal val labels: PrintLabels,
    /** The [UiText]s in [document], read ahead like [labels]. */
    private val words: Map<UiText, String>,
    private val bodyFont: FontFamily,
    private val titleFont: FontFamily,
    private val fontResolver: FontFamily.Resolver,
    private val locales: LocaleList,
) {
    /** Lays the recipe out on paper of this size, in 1/96 inch. Safe to call from any thread. */
    internal fun layout(width: Float, height: Float): PrintLayout {
        // Small paper, like A5, gets the same page made smaller instead of very narrow columns.
        val shrink = (width / MIN_WIDTH).coerceAtMost(1f)
        fun layout(size: BodySize) = PrintLayout(
            document, photo, labels, words, width / shrink, height / shrink, size, bodyFont, titleFont,
            // Not shared: a measurer keeps its own cache, which isn't meant for several threads.
            TextMeasurer(fontResolver, locales, Density(1f), LayoutDirection.Ltr, cacheSize = 0),
        )
        val regular = layout(BodySize.Regular)
        if (regular.pageCount == 1) return regular
        // Slightly smaller text, but only where it saves a page.
        return layout(BodySize.Small).takeIf { it.pageCount < regular.pageCount } ?: regular
    }

    private companion object {
        const val MIN_WIDTH = 700f
    }
}

@Composable
internal fun rememberPrintout(document: PrintDocument, photo: ImageBitmap?): RecipePrintout {
    val body = dmSansVariableFontFamily()
    val title = dmSerifDisplayFontFamily()
    val resolver = LocalFontFamilyResolver.current
    val locales = LocalLocaleList.current
    val labels = printLabels()
    val words = (document.facts.map { it.label } + document.ingredients.flatMap { it.items }.map { it.name })
        .distinct().associateWith { it.asString() }
    return remember(document, photo, labels, words, body, title, resolver, locales) {
        RecipePrintout(document, photo, labels, words, body, title, resolver, locales)
    }
}

/** The words on the page, read ahead because pages are laid out outside the composition. */
internal data class PrintLabels(
    val ingredients: String,
    val steps: String,
    val notes: String,
    val ingredientsContinued: String,
    val stepsContinued: String,
    val notesContinued: String,
    val ingredientsAndStepsContinued: String,
    val ingredientsAndNotesContinued: String,
    /** Still with its placeholders: the page count is only known once the paper is. */
    private val pageNumber: String,
    /** The file name of a recipe without a usable title. */
    val untitled: String,
) {
    fun pageNumber(page: Int, count: Int): String = pageNumber.replace($$"%1$d", "$page").replace($$"%2$d", "$count")
}

@Composable
private fun printLabels() = PrintLabels(
    ingredients = stringResource(Res.string.print_ingredients),
    steps = stringResource(Res.string.print_steps),
    notes = stringResource(Res.string.print_notes),
    ingredientsContinued = stringResource(Res.string.print_ingredients_continued),
    stepsContinued = stringResource(Res.string.print_steps_continued),
    notesContinued = stringResource(Res.string.print_notes_continued),
    ingredientsAndStepsContinued = stringResource(Res.string.print_ingredients_steps_continued),
    ingredientsAndNotesContinued = stringResource(Res.string.print_ingredients_notes_continued),
    pageNumber = stringResource(Res.string.print_page_number),
    untitled = stringResource(Res.string.print_untitled),
)

private enum class PrintPart { Ingredients, Steps, Notes }

/** Steps and notes: about 11 or 10.5 points. */
internal enum class BodySize(val font: Int, val line: Int, val gap: Float) {
    Regular(font = 15, line = 21, gap = 11f),
    Small(font = 14, line = 19, gap = 7f),
}

internal class PrintLayout(
    private val document: PrintDocument,
    private val photo: ImageBitmap?,
    private val labels: PrintLabels,
    private val words: Map<UiText, String>,
    private val width: Float,
    private val height: Float,
    size: BodySize,
    private val bodyFont: FontFamily,
    private val titleFont: FontFamily,
    private val measurer: TextMeasurer,
) {
    private val contentWidth = width - 2 * SIDE
    private val body = style(size.font, size.line)
    private val small = style(14, 20)

    private val title = measure(
        AnnotatedString(document.title), style(36, 42, titleFont, FontWeight.Normal),
        contentWidth - if (photo == null) 0f else PHOTO_WIDTH + PHOTO_GAP,
    )
    private val facts = placeFacts(title.constraintsWidth)
    private val headerHeight = max(
        title.textHeight + (facts.lastOrNull()?.let { FACTS_GAP + it.second.y + FACT_LINE } ?: 0f),
        if (photo == null) 0f else PHOTO_HEIGHT,
    ) + 12f + RULE

    private val ingredients = ingredientItems()
    private val narrowX = if (ingredients.isEmpty()) 0f else INGREDIENTS_WIDTH + COLUMN_GAP
    private val mainNarrow = mainItems(contentWidth - narrowX, size)
    private val mainWide = if (ingredients.isEmpty()) mainNarrow else mainItems(contentWidth, size)

    private val firstTop = TOP + headerHeight + 14f
    private val laterTop = TOP + 20f + 10f + RULE + 18f
    private val pages: List<PrintPage> = paginate(
        ingredients = ingredients.map { it.block },
        mainNarrow = mainNarrow.map { it.block },
        mainWide = mainWide.map { it.block },
        firstPageHeight = height - BOTTOM - firstTop,
        laterPageHeight = height - BOTTOM - laterTop,
    )

    val pageCount: Int get() = pages.size

    /** Fills the whole drawing area with page [index], which should have the paper's shape. */
    fun DrawScope.drawPage(index: Int) {
        drawRect(Color.White)
        scale(this.size.width / width, pivot = Offset.Zero) {
            val page = pages[index]
            if (index == 0) drawHeader() else drawContinuedHeader(page)
            val top = if (index == 0) firstTop else laterTop
            page.ingredients.forEach { ingredients[it.block].run { draw(SIDE, top, it) } }
            val main = if (page.twoColumns) mainNarrow else mainWide
            val x = SIDE + if (page.twoColumns) narrowX else 0f
            page.main.forEach { main[it.block].run { draw(x, top, it) } }
            drawFooter(index)
        }
    }

    // region Header and footer

    private fun placeFacts(maxWidth: Float): List<Pair<TextLayoutResult, Offset>> {
        var x = 0f
        var y = 0f
        return document.facts.map { fact ->
            val text = buildAnnotatedString {
                withStyle(SpanStyle(color = GRAY)) { append(words.getValue(fact.label)) }
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(fact.value) }
            }
            val layout = measure(text, small, maxWidth)
            val textWidth = layout.lineRight()
            if (x > 0f && x + textWidth > maxWidth) {
                x = 0f
                y += FACT_LINE + 4f
            }
            (layout to Offset(x, y)).also { x += textWidth + 20f }
        }
    }

    private fun DrawScope.drawHeader() {
        drawText(title, topLeft = Offset(SIDE, TOP))
        facts.forEach { [layout, at] ->
            drawText(layout, topLeft = at + Offset(SIDE, TOP + title.textHeight + FACTS_GAP))
        }
        if (photo != null) drawPhoto(photo, Offset(width - SIDE - PHOTO_WIDTH, TOP))
        drawRect(INK, Offset(SIDE, TOP + headerHeight - RULE), Size(contentWidth, RULE))
    }

    private fun DrawScope.drawPhoto(photo: ImageBitmap, at: Offset) {
        // Cropped to fill, around the middle.
        val zoom = max(PHOTO_WIDTH / photo.width, PHOTO_HEIGHT / photo.height)
        val source = IntSize((PHOTO_WIDTH / zoom).roundToInt(), (PHOTO_HEIGHT / zoom).roundToInt())
        val shape = Path().apply {
            addRoundRect(RoundRect(Rect(at, Size(PHOTO_WIDTH, PHOTO_HEIGHT)), CornerRadius(8f)))
        }
        clipPath(shape) {
            drawImage(
                photo,
                srcOffset = IntOffset((photo.width - source.width) / 2, (photo.height - source.height) / 2),
                srcSize = source,
                dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
                dstSize = IntSize(PHOTO_WIDTH.toInt(), PHOTO_HEIGHT.toInt()),
                filterQuality = FilterQuality.High,
            )
        }
    }

    private fun DrawScope.drawContinuedHeader(page: PrintPage) {
        val label = measure(AnnotatedString(page.contents()), small.copy(color = DARK_GRAY), contentWidth)
        val labelWidth = label.lineRight()
        val name = measure(
            AnnotatedString(document.title), small.copy(fontWeight = FontWeight.Bold),
            contentWidth - labelWidth - 24f, maxLines = 1,
        )
        drawText(name, topLeft = Offset(SIDE, TOP))
        drawText(label, topLeft = Offset(width - SIDE - labelWidth, TOP))
        drawRect(INK, Offset(SIDE, TOP + 30f), Size(contentWidth, RULE))
    }

    /** "Steps, continued", or whatever else a page after the first starts with. */
    private fun PrintPage.contents(): String {
        val main = main.firstOrNull()?.let { mainWide[it.block].part }
        val starts = main != null && mainWide[this.main.first().block] is Heading
        return when (main) {
            null, PrintPart.Ingredients -> labels.ingredientsContinued
            PrintPart.Steps -> when {
                ingredients.isNotEmpty() -> labels.ingredientsAndStepsContinued
                starts -> labels.steps
                else -> labels.stepsContinued
            }
            PrintPart.Notes -> when {
                ingredients.isNotEmpty() -> labels.ingredientsAndNotesContinued
                starts -> labels.notes
                else -> labels.notesContinued
            }
        }
    }

    private fun DrawScope.drawFooter(index: Int) {
        val bottom = height - 40f
        drawRect(LIGHT_GRAY, Offset(SIDE, bottom - 25f), Size(contentWidth, 1f))
        val style = style(12, 16).copy(color = DARK_GRAY)
        var room = contentWidth
        if (pages.size > 1) {
            val number = measure(AnnotatedString(labels.pageNumber(index + 1, pages.size)), style, contentWidth)
            drawText(number, topLeft = Offset(width - SIDE - number.lineRight(), bottom - 16f))
            room -= number.lineRight() + 24f
        }
        document.source?.let {
            drawText(measure(AnnotatedString(it), style, room, maxLines = 1), topLeft = Offset(SIDE, bottom - 16f))
        }
    }

    // endregion

    // region Blocks

    private fun ingredientItems(): List<Item> = buildList {
        if (document.ingredients.all { it.items.isEmpty() }) return@buildList
        add(Heading(labels.ingredients, PrintPart.Ingredients, INGREDIENTS_WIDTH, before = 0f))
        document.ingredients.forEachIndexed { index, section ->
            section.title?.let { add(Section(it, PrintPart.Ingredients, INGREDIENTS_WIDTH, before = if (index == 0) 2f else 14f, ruled = false)) }
            section.items.forEach { item ->
                val text = buildAnnotatedString {
                    item.amount?.let { amount ->
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(amount) }
                        append(" ")
                    }
                    append(words.getValue(item.name))
                }
                add(Ingredient(measure(text, style(14, 19), INGREDIENTS_WIDTH - 21f), before = if (last() is Ingredient) 8f else 4f))
            }
        }
    }

    private fun mainItems(width: Float, size: BodySize): List<Item> = buildList {
        if (document.steps.isNotEmpty()) add(Heading(labels.steps, PrintPart.Steps, width, before = 0f))
        document.steps.forEach { step ->
            step.section?.let { add(Section(it, PrintPart.Steps, width, before = if (last() is Heading) 0f else size.gap + 4f, ruled = true)) }
            val text = buildAnnotatedString {
                step.summary?.let {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(it) }
                    append(" ")
                }
                append(step.text)
            }
            val before = when (last()) {
                is Heading -> 0f
                is Section -> 6f
                else -> size.gap
            }
            val number = measure(AnnotatedString("${step.number}"), body.copy(fontWeight = FontWeight.Bold), width)
            add(Step(number, measure(text, body, width - STEP_INDENT), before))
        }
        if (document.notes.isNotEmpty()) add(Heading(labels.notes, PrintPart.Notes, width, before = 26f))
        document.notes.forEach { note ->
            val text = buildAnnotatedString {
                note.title?.let {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(it) }
                    append(" ")
                }
                append(note.text)
            }
            add(Note(measure(text, body, width), before = if (last() is Heading) 0f else 8f))
        }
    }

    /** Something in a column. [part] is what it belongs to, for the header of a later page. */
    private abstract inner class Item(
        val text: TextLayoutResult,
        val part: PrintPart,
        before: Float,
        after: Float = 0f,
        heading: Boolean = false,
    ) {
        val block = PrintBlock(text.lineCount, text.lineHeight, before, heading, after)

        abstract fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice)

        /** Only the lines in [slice], since a long step can go on over the page. */
        protected fun DrawScope.drawLines(x: Float, y: Float, slice: PrintSlice) {
            val above = slice.fromLine * text.lineHeight
            if (slice.fromLine == 0 && slice.toLine == text.lineCount) {
                drawText(text, topLeft = Offset(x, y))
            } else {
                clipRect(x, y, x + text.constraintsWidth, y + (slice.toLine - slice.fromLine) * text.lineHeight) {
                    drawText(text, topLeft = Offset(x, y - above))
                }
            }
        }
    }

    private inner class Heading(text: String, part: PrintPart, width: Float, before: Float) : Item(
        measure(AnnotatedString(text), style(22, 28, titleFont, FontWeight.Normal), width), part, before, after = 8f, heading = true,
    ) {
        override fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice) = drawLines(x, top + slice.y, slice)
    }

    private inner class Section(title: String, part: PrintPart, private val width: Float, before: Float, private val ruled: Boolean) : Item(
        measure(AnnotatedString(title), small.copy(fontWeight = FontWeight.Bold), width), part, before,
        after = if (ruled) 3f else 0f, heading = true,
    ) {
        override fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice) {
            drawLines(x, top + slice.y, slice)
            if (ruled) drawRect(LIGHT_GRAY, Offset(x, top + slice.y + text.textHeight + 2f), Size(width, 1f))
        }
    }

    private inner class Ingredient(text: TextLayoutResult, before: Float) : Item(text, PrintPart.Ingredients, before) {
        override fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice) {
            val y = top + slice.y
            if (slice.fromLine == 0) {
                drawRoundRect(GRAY, Offset(x + 0.5f, y + 4f), Size(11f, 11f), CornerRadius(2f), Stroke(1f))
            }
            drawLines(x + 21f, y, slice)
        }
    }

    private inner class Step(private val number: TextLayoutResult, text: TextLayoutResult, before: Float) : Item(text, PrintPart.Steps, before) {
        override fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice) {
            val y = top + slice.y
            if (slice.fromLine == 0) drawText(number, topLeft = Offset(x + 20f - number.lineRight(), y))
            drawLines(x + STEP_INDENT, y, slice)
        }
    }

    private inner class Note(text: TextLayoutResult, before: Float) : Item(text, PrintPart.Notes, before) {
        override fun DrawScope.draw(x: Float, top: Float, slice: PrintSlice) = drawLines(x, top + slice.y, slice)
    }

    // endregion

    private fun style(size: Int, line: Int, font: FontFamily = bodyFont, weight: FontWeight = FontWeight.Normal) = TextStyle(
        color = INK,
        fontFamily = font,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        // Every line equally tall, the first and last too, so lines can be counted into pages.
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        // Letters are placed exactly rather than on screen pixels, since a page is drawn at many scales.
        textMotion = TextMotion.Animated,
    )

    private fun measure(text: AnnotatedString, style: TextStyle, width: Float, maxLines: Int = Int.MAX_VALUE) = measurer.measure(
        text, style,
        overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
        maxLines = maxLines,
        constraints = Constraints(maxWidth = width.toInt().coerceAtLeast(1)),
    )

    private val TextLayoutResult.lineHeight: Float get() = layoutInput.style.lineHeight.value
    private val TextLayoutResult.textHeight: Float get() = lineCount * lineHeight
    private val TextLayoutResult.constraintsWidth: Float get() = layoutInput.constraints.maxWidth.toFloat()
    private fun TextLayoutResult.lineRight(): Float = ceil(getLineRight(0))

    private companion object {
        const val SIDE = 60f
        const val TOP = 52f
        const val BOTTOM = 72f
        const val INGREDIENTS_WIDTH = 228f
        const val COLUMN_GAP = 32f
        const val STEP_INDENT = 32f
        const val PHOTO_WIDTH = 188f
        const val PHOTO_HEIGHT = 136f
        const val PHOTO_GAP = 28f
        const val FACTS_GAP = 10f
        const val FACT_LINE = 20f
        const val RULE = 2f
        val INK = Color(0xFF17191C)
        val DARK_GRAY = Color(0xFF404347)
        val GRAY = Color(0xFF5F6269)
        val LIGHT_GRAY = Color(0xFFC8C9CE)
    }
}
