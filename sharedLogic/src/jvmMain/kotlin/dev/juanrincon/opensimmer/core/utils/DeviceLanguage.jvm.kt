package dev.juanrincon.opensimmer.core.utils

import java.util.Locale

internal actual fun deviceLanguage(): DeviceLanguage = Locale.getDefault().let {
    DeviceLanguage(tag = it.toLanguageTag(), name = it.getDisplayLanguage(Locale.ENGLISH))
}
