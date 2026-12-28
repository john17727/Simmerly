package dev.juanrincon.opensimmer.recipes.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class MarkdownPlainTextTest {

    @Test
    fun formattingAndLinksBecomePlainWords() {
        assertThat("Bake at **400°F**, *covered*, with [this foil](https://a.b/c) and `salt`".markdownToPlainText())
            .isEqualTo("Bake at 400°F, covered, with this foil and salt")
    }

    @Test
    fun boldAndItalicTogetherLoseBothMarkers() {
        assertThat("***very*** ~~dry~~ __hot__".markdownToPlainText()).isEqualTo("very dry hot")
    }

    @Test
    fun listsHeadingsAndQuotesKeepTheirLines() {
        assertThat("## Mix\n- garlic\n* salt\n> gently".markdownToPlainText()).isEqualTo("Mix\ngarlic\nsalt\ngently")
    }

    @Test
    fun textWithoutMarkdownIsUntouched() {
        val text = "2 * 3 * 4 cups, half_and_half_cream, 5-6 eggs"
        assertThat(text.markdownToPlainText()).isEqualTo(text)
    }
}
