package dev.juanrincon.opensimmer.core.utils

/** The language the device is set to. */
internal data class DeviceLanguage(
    /** For an `Accept-Language` header, e.g. `en-US`. */
    val tag: String,
    /** In English, e.g. `Spanish`. */
    val name: String,
)

internal expect fun deviceLanguage(): DeviceLanguage
