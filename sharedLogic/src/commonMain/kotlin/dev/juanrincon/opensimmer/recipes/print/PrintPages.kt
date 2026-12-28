package dev.juanrincon.opensimmer.recipes.print

/** Text already measured for one column width. Only whole lines are ever moved to another page. */
data class PrintBlock(
    val lines: Int,
    val lineHeight: Float,
    /** The gap above it. Left out at the top of a column. */
    val spaceBefore: Float = 0f,
    /** A heading, which never ends a page. */
    val keepWithNext: Boolean = false,
    /** Space inside the block below its lines, such as a rule under a heading. */
    val spaceAfter: Float = 0f,
) {
    val height: Float get() = lines * lineHeight + spaceAfter
}

/** Where lines [fromLine] until [toLine] of a block go, [y] from the top of the column. */
data class PrintSlice(val block: Int, val fromLine: Int, val toLine: Int, val y: Float)

data class PrintPage(
    /** Empty once the ingredients have run out: the page is then a single wide column. */
    val ingredients: List<PrintSlice>,
    val main: List<PrintSlice>,
    /** Whether [main] sits beside the ingredients, so it was measured at the narrow width. */
    val twoColumns: Boolean,
)

/**
 * Splits a recipe into pages. Ingredients run down the left and the steps, then the notes, down
 * the right ([mainNarrow]). Once the ingredients run out, the steps get the whole width
 * ([mainWide]: the same blocks, measured again).
 */
fun paginate(
    ingredients: List<PrintBlock>,
    mainNarrow: List<PrintBlock>,
    mainWide: List<PrintBlock>,
    firstPageHeight: Float,
    laterPageHeight: Float,
): List<PrintPage> {
    require(mainNarrow.size == mainWide.size) { "Both widths must have the same blocks" }
    val pages = mutableListOf<PrintPage>()
    var left = Cursor()
    var right = Cursor()
    while (pages.isEmpty() || left.block < ingredients.size || right.block < mainWide.size) {
        val height = if (pages.isEmpty()) firstPageHeight else laterPageHeight
        val twoColumns = left.block < ingredients.size
        val leftFill = fill(ingredients, left, height, canSplit = true)
        // Lines break elsewhere at the other width, so a step is only ever split at the wide one,
        // where the rest of it is sure to go on.
        val rightFill = fill(if (twoColumns) mainNarrow else mainWide, right, height, canSplit = !twoColumns)
        pages += PrintPage(leftFill.slices, rightFill.slices, twoColumns)
        left = leftFill.next
        right = rightFill.next
    }
    return pages
}

private data class Cursor(val block: Int = 0, val line: Int = 0)

private class Fill(val slices: List<PrintSlice>, val next: Cursor)

/** Fills one column from [start]. With [canSplit], it always takes at least one line. */
private fun fill(blocks: List<PrintBlock>, start: Cursor, height: Float, canSplit: Boolean): Fill {
    val slices = mutableListOf<PrintSlice>()
    var cursor = start
    var y = 0f
    while (cursor.block < blocks.size) {
        val block = blocks[cursor.block]
        val top = if (slices.isEmpty()) 0f else y + block.spaceBefore
        val linesLeft = block.lines - cursor.line
        val bottom = top + linesLeft * block.lineHeight + block.spaceAfter
        if (bottom + heightKeptWith(blocks, cursor.block) <= height + ROUNDING) {
            slices += PrintSlice(cursor.block, cursor.line, block.lines, top)
            cursor = Cursor(cursor.block + 1)
            y = bottom
            continue
        }
        // Only what can't fit on a page of its own is split. A heading above it stays with it.
        val onlyHeadingsAbove = slices.all { blocks[it.block].keepWithNext }
        if (!canSplit || !onlyHeadingsAbove) {
            if (!onlyHeadingsAbove) {
                // Headings at the bottom go along with what they head.
                while (slices.isNotEmpty() && blocks[slices.last().block].keepWithNext) {
                    cursor = Cursor(slices.removeLast().block)
                }
            } else {
                slices.clear()
                cursor = start
            }
            break
        }
        val fitting = ((height + ROUNDING - top) / block.lineHeight).toInt().coerceIn(1, linesLeft)
        slices += PrintSlice(cursor.block, cursor.line, cursor.line + fitting, top)
        cursor = if (fitting == linesLeft) Cursor(cursor.block + 1) else Cursor(cursor.block, cursor.line + fitting)
        y = top + fitting * block.lineHeight
        // A heading that didn't fit with the block below it goes on to that block, which is split.
        if (!block.keepWithNext) break
    }
    return Fill(slices, cursor)
}

/** The room a heading needs below it: whatever follows, up to the end of the first real block. */
private fun heightKeptWith(blocks: List<PrintBlock>, index: Int): Float {
    var needed = 0f
    var current = index
    while (blocks[current].keepWithNext && current + 1 < blocks.size) {
        current++
        needed += blocks[current].spaceBefore + blocks[current].height
    }
    return needed
}

/** Text measures are rounded, and a hair too much shouldn't cost a page. */
private const val ROUNDING = 0.5f
