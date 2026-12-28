package dev.juanrincon.opensimmer.core.presentation

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** A key missing from a string file shows up as its raw name on that platform, so both are checked here. */
class UiTextStringsTest {

    private val catalog = Json.parseToJsonElement(File("../iosApp/iosApp/Resources/Localizable.xcstrings").readText())
        .jsonObject.getValue("strings").jsonObject

    @Test
    fun everyKeyReadsTheSameOnIosAsInCompose() {
        StringKey.entries.forEach { key ->
            val name = key.resourceName
            val ios = english(name)?.unit()?.replace(Regex("""%(\d)\$@"""), "%$1\\${'$'}s")
            assertEquals(englishStrings[name]?.unescaped(), ios?.unescaped(), name)
        }
    }

    @Test
    fun everyPluralReadsTheSameOnIosAsInCompose() {
        PluralKey.entries.forEach { key ->
            val forms = english(key.resourceName)?.at("variations")?.at("plural")
            listOf("one", "other").forEach { quantity ->
                val name = "${key.resourceName}.$quantity"
                assertEquals(englishStrings.getValue(name), forms?.at(quantity)?.unit()?.replace("%lld", "%1\$s"), name)
            }
        }
    }

    private fun english(name: String) = catalog[name]?.at("localizations")?.at("en")

    private fun JsonElement.at(name: String): JsonObject? = jsonObject[name]?.jsonObject

    private fun JsonElement.unit(): String? = at("stringUnit")?.get("value")?.jsonPrimitive?.content

    private fun String.unescaped() = replace("\\'", "'")
}
