package dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin

import io.ktor.http.Url
import io.ktor.util.AttributeKey

// Prefer typed Url override
internal val BaseUrlOverrideUrl = AttributeKey<Url>("BaseUrlOverrideUrl")

// Keep string override for convenience (parsed safely)
internal val BaseUrlOverride = AttributeKey<String>("BaseUrlOverride")

// Per-call opt-out
internal val SkipDynamicBaseUrl = AttributeKey<Boolean>("SkipDynamicBaseUrl")
