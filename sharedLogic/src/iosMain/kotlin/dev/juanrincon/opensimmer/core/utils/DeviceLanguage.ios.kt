package dev.juanrincon.opensimmer.core.utils

import platform.Foundation.NSLocale
import platform.Foundation.localizedStringForLanguageCode
import platform.Foundation.preferredLanguages

internal actual fun deviceLanguage(): DeviceLanguage {
    val tag = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en"
    val name = NSLocale(localeIdentifier = "en").localizedStringForLanguageCode(tag.substringBefore('-'))
    return DeviceLanguage(tag = tag, name = name ?: "English")
}
