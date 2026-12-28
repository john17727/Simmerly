package dev.juanrincon.opensimmer.recipes.imports

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import kotlin.test.Test

class ImportLinksTest {

    @Test
    fun theFirstLinkIsTakenOutOfSharedText() {
        assertThat(ImportLinks.first("Try this! https://www.example.com/noodles?x=1. So good"))
            .isEqualTo("https://www.example.com/noodles?x=1")
        assertThat(ImportLinks.first("(see http://a.example/x)")).isEqualTo("http://a.example/x")
        assertThat(ImportLinks.first("https://en.example.org/Pasta_(dish)")).isEqualTo("https://en.example.org/Pasta_(dish)")
        assertThat(ImportLinks.first("www.example.com/soup")).isEqualTo("https://www.example.com/soup")
        assertThat(ImportLinks.first("Grandma's soup, 2 cups of water")).isNull()
    }

    @Test
    fun aListKeepsEachPageOnce() {
        assertThat(ImportLinks.all("https://a.example/x\n\nhttps://www.a.example/x/\nhttps://b.example/y"))
            .containsExactly("https://a.example/x", "https://b.example/y")
    }

    @Test
    fun aTypedAddressNeedsNoScheme() {
        assertThat(ImportLinks.parse(" example.com/soup ")).isEqualTo("https://example.com/soup")
        assertThat(ImportLinks.parse("https://example.com")).isEqualTo("https://example.com")
        assertThat(ImportLinks.parse("http://192.168.1.4:9000/x")).isEqualTo("http://192.168.1.4:9000/x")
        assertThat(ImportLinks.parse("soup")).isNull()
        assertThat(ImportLinks.parse("chicken soup.")).isNull()
        assertThat(ImportLinks.parse("ftp://example.com/x")).isNull()
        assertThat(ImportLinks.parse("https://")).isNull()
        assertThat(ImportLinks.parse("")).isNull()
    }

    @Test
    fun theSamePageHasTheSameKey() {
        val key = ImportLinks.key("https://example.com/Soup")
        listOf(
            "http://example.com/Soup",
            "https://www.EXAMPLE.com/Soup/",
            "https://example.com/Soup#comments",
            "https://example.com/Soup?utm_source=mail&fbclid=1",
            "https://example.com/Soup/?utm_source=mail",
        ).forEach { assertThat(ImportLinks.key(it)).isEqualTo(key) }

        assertThat(ImportLinks.key("https://example.com/Soup?id=2")).isNotEqualTo(key)
        assertThat(ImportLinks.key("https://example.com/Stew")).isNotEqualTo(key)
    }
}
