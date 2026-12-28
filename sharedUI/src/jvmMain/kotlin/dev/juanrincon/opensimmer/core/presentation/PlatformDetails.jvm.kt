package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Locale

@Composable
actual fun rememberPlatformDetails(): PlatformDetails = remember {
    PlatformDetails(
        os = listOfNotNull(System.getProperty("os.name"), System.getProperty("os.version")).joinToString(" "),
        device = System.getProperty("os.arch").orEmpty(),
        appBuild = null,
        language = Locale.getDefault().getDisplayName(Locale.ENGLISH),
        desktop = true,
    )
}
