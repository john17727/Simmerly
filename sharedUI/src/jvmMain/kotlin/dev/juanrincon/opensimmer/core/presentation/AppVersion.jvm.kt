package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

@Composable
actual fun rememberAppVersion(): String =
    // Set by jpackage for packaged builds; absent when run from Gradle.
    System.getProperty("jpackage.app-version").orEmpty()
