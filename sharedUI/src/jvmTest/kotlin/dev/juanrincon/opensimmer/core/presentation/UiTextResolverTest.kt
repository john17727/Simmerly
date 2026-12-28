package dev.juanrincon.opensimmer.core.presentation

import kotlinx.coroutines.runBlocking
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UiTextResolverTest {

    private val locale = Locale.getDefault()

    @BeforeTest
    fun useEnglish() = Locale.setDefault(Locale.US)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(locale)

    @Test
    fun textInsideTextIsResolvedToo() = runBlocking {
        val count = UiText.Plural(PluralKey.RecipeCount, 12)
        val name = UiText.Dynamic("100% %1\$s")
        val text = UiText.Resource(StringKey.CookbookWouldHoldNow, listOf(count, name, UiText.Dynamic("9")))
        assertEquals("12 recipes would be in 100% %1\$s (now 9).", text.asStringSuspend())
    }

    @Test
    fun oneIsSingular() = runBlocking {
        assertEquals("Made 1 week ago", UiText.Plural(PluralKey.MadeWeeksAgo, 1).asStringSuspend())
    }

    @Test
    fun joinedPartsKeepTheirSeparator() = runBlocking {
        val parts = listOf(UiText.Resource(StringKey.CookbookPublic), UiText.Dynamic("Home"))
        assertEquals("Public · Home", UiText.Joined(parts, " · ").asStringSuspend())
    }

    @Test
    fun everyKeyHasItsString() = runBlocking {
        val args = List(3) { UiText.Dynamic("x") }
        StringKey.entries.forEach { UiText.Resource(it, args).asStringSuspend() }
        PluralKey.entries.forEach { UiText.Plural(it, 2).asStringSuspend() }
    }
}
