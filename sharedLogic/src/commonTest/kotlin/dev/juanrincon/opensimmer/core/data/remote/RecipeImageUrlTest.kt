package dev.juanrincon.opensimmer.core.data.remote

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class RecipeImageUrlTest {
    private val host = "https://m.example"

    @Test
    fun aNewPhotoGetsANewUrl() {
        assertThat(recipeImageUrl(host, "r1", "aB3x"))
            .isEqualTo("https://m.example/api/media/recipes/r1/images/original.webp?version=aB3x")
        assertThat(recipeImageUrl(host, "r1", "Zz9y")).isNotEqualTo(recipeImageUrl(host, "r1", "aB3x"))
    }

    @Test
    fun withoutAKeyTheUrlIsPlain() {
        val plain = "https://m.example/api/media/recipes/r1/images/original.webp"
        assertThat(recipeImageUrl(host, "r1", null)).isEqualTo(plain)
        assertThat(recipeImageUrl(host, "r1", "")).isEqualTo(plain)
    }

    @Test
    fun replacingAKeyDropsTheOldOne() {
        assertThat(withRecipeImageKey(recipeImageUrl(host, "r1", "old"), "new")).isEqualTo(recipeImageUrl(host, "r1", "new"))
    }

    @Test
    fun aUrlReadsBackAsItsRecipeAndKey() {
        assertThat(parseRecipeImageUrl(recipeImageUrl(host, "r1", "aB3x", RecipeImageSize.Thumbnail))).isEqualTo("r1" to "aB3x")
        assertThat(parseRecipeImageUrl(recipeImageUrl(host, "r1", null))).isEqualTo("r1" to null)
        assertThat(parseRecipeImageUrl(recipeImageUrl(host, "r1", "a b/c.webp"))).isEqualTo("r1" to "abcwebp")
        assertThat(parseRecipeImageUrl(timelineImageUrl(host, "r1", "e1"))).isNull()
    }
}
