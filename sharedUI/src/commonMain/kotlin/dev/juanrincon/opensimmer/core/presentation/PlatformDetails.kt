package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

/** What the device says about itself, for feedback reports. */
data class PlatformDetails(
    /** e.g. "Android 16" or "Mac OS X 15.2". */
    val os: String,
    /** e.g. "Pixel 9"; blank when unknown. */
    val device: String,
    /** The app's build number, where the platform has one. */
    val appBuild: String?,
    /** The device language, e.g. "English (United States)". */
    val language: String,
    /** True on desktop, where the details row shows a computer instead of a phone. */
    val desktop: Boolean,
)

@Composable
expect fun rememberPlatformDetails(): PlatformDetails
