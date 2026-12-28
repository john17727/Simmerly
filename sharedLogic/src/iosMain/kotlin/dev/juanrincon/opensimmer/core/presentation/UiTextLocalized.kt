package dev.juanrincon.opensimmer.core.presentation

import platform.Foundation.NSBundle

/**
 * This text from the app's `Localizable.xcstrings`, for the notifications Kotlin posts itself.
 * SwiftUI has its own `UiText.localized`, which also does plurals: their rules are lost when the
 * string crosses into Kotlin.
 */
internal fun UiText.localized(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> args.map { it.localized() }.let { values ->
        PLACEHOLDER.replace(localizedString(key.resourceName)) { values[it.groupValues[1].toInt() - 1] }
    }
    is UiText.Plural -> error("$key: Kotlin can't resolve a plural on iOS")
    is UiText.Joined -> parts.joinToString(separator) { it.localized() }
}

private fun localizedString(key: String): String =
    NSBundle.mainBundle.localizedStringForKey(key, value = null, table = null)

private val PLACEHOLDER = Regex("""%(\d)\$@""")
