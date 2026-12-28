package dev.juanrincon.opensimmer.core.presentation

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's English strings by name; a plural's are `name.one` and `name.other`. */
internal val englishStrings: Map<String, String> by lazy {
    val file = File("../sharedUI/src/commonMain/composeResources/values/strings.xml")
    val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    fun elements(parent: Element, tag: String) =
        parent.getElementsByTagName(tag).let { nodes -> List(nodes.length) { nodes.item(it) as Element } }
    val strings = elements(root, "string").associate { it.getAttribute("name") to it.textContent }
    val plurals = elements(root, "plurals").flatMap { plural ->
        elements(plural, "item").map { "${plural.getAttribute("name")}.${it.getAttribute("quantity")}" to it.textContent }
    }
    strings + plurals
}

/** This text as the app shows it in English, so tests can check how it reads. */
internal fun UiText.english(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> fill(englishStrings.getValue(key.resourceName), args.map { it.english() })
    is UiText.Plural -> fill(
        englishStrings.getValue(key.resourceName + if (count == 1) ".one" else ".other"),
        listOf(count.toString()),
    )
    is UiText.Joined -> parts.joinToString(separator) { it.english() }
}

private fun fill(format: String, args: List<String>): String =
    Regex("""%(\d)\${'$'}s""").replace(format) { args[it.groupValues[1].toInt() - 1] }
