package dev.juanrincon.opensimmer.recipes.print

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PrintPagesTest {
    private fun text(lines: Int, gap: Float = 0f) = PrintBlock(lines, lineHeight = 10f, spaceBefore = gap)
    private val heading = PrintBlock(1, 10f, keepWithNext = true)

    private fun pages(
        ingredients: List<PrintBlock> = emptyList(),
        narrow: List<PrintBlock> = emptyList(),
        wide: List<PrintBlock> = narrow,
        first: Float = 100f,
        later: Float = 100f,
    ) = paginate(ingredients, narrow, wide, first, later)

    private fun List<PrintPage>.mainBlocks() = map { page -> page.main.map { it.block } }

    @Test
    fun `a short recipe is one page with two columns`() {
        val pages = pages(listOf(text(2), text(1, gap = 5f)), listOf(text(3), text(2, gap = 7f)))
        assertEquals(1, pages.size)
        assertTrue(pages[0].twoColumns)
        assertEquals(listOf(0f, 25f), pages[0].ingredients.map { it.y })
        assertEquals(listOf(0f, 37f), pages[0].main.map { it.y })
    }

    @Test
    fun `an empty recipe still has a page`() {
        assertEquals(1, pages().size)
    }

    @Test
    fun `steps that don't fit go on at full width without being split`() {
        val pages = pages(listOf(text(1)), List(3) { text(4) }, List(3) { text(2) })
        assertEquals(listOf(listOf(0, 1), listOf(2)), pages.mainBlocks())
        assertEquals(false, pages[1].twoColumns)
        assertEquals(2, pages[1].main.single().toLine)
    }

    @Test
    fun `the gap above a block is left out at the top of a page`() {
        val pages = pages(narrow = listOf(text(8), text(8, gap = 7f)))
        assertEquals(0f, pages[1].main.single().y)
    }

    @Test
    fun `a heading moves to the next page with what it heads`() {
        val pages = pages(narrow = listOf(text(7), heading, text(3)))
        assertEquals(listOf(listOf(0), listOf(1, 2)), pages.mainBlocks())
    }

    @Test
    fun `ingredients that run over keep both columns on the next page`() {
        val pages = pages(List(15) { text(1) }, List(4) { text(8) })
        assertEquals(listOf(true, true, false, false), pages.map { it.twoColumns })
        assertEquals((10..14).toList(), pages[1].ingredients.map { it.block })
        assertEquals(listOf(listOf(0), listOf(1), listOf(2), listOf(3)), pages.mainBlocks())
    }

    @Test
    fun `a step longer than a page is split between lines`() {
        val pages = pages(narrow = listOf(text(2), text(25), text(1)))
        assertEquals(listOf(listOf(0), listOf(1), listOf(1), listOf(1, 2)), pages.mainBlocks())
        assertEquals(listOf(0 to 10, 10 to 20, 20 to 25), pages.drop(1).map { it.main[0].fromLine to it.main[0].toLine })
        assertEquals(50f, pages[3].main[1].y)
    }

    @Test
    fun `a heading stays above a step longer than a page`() {
        val pages = pages(narrow = listOf(heading, text(12)))
        assertEquals(listOf(0 to 1, 0 to 9), pages[0].main.map { it.fromLine to it.toLine })
        assertEquals(9 to 12, pages[1].main.single().let { it.fromLine to it.toLine })
    }

    @Test
    fun `a step longer than a page waits until the ingredients are done`() {
        val pages = pages(listOf(text(1)), listOf(heading, text(30)), listOf(heading, text(15)))
        assertEquals(emptyList(), pages[0].main)
        assertEquals(listOf(0, 1), pages[1].main.map { it.block })
        assertEquals(3, pages.size)
    }

    @Test
    fun `every line is printed exactly once in order`() {
        val blocks = List(40) { if (it % 7 == 0) heading else text(it % 13 + 1, gap = 3f) }
        for (room in listOf(35f, 60f, 100f, 333f)) {
            val printed = pages(blocks, blocks, first = room / 2, later = room)
            for (column in listOf(printed.flatMap { it.ingredients }, printed.flatMap { it.main })) {
                val lines = column.flatMap { s -> (s.fromLine until s.toLine).map { s.block to it } }
                assertEquals(blocks.flatMapIndexed { i, b -> List(b.lines) { i to it } }, lines, "room $room")
            }
        }
    }
}
