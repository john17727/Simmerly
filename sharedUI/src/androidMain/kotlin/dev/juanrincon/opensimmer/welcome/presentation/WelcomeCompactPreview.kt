package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO, wallpaper = 1)
@Composable
private fun DynamicPreview() {
    PreviewContextConfigurationEffect()
    OpenSimmerTheme(dynamicColor = true) {
        CompactWelcome(
            state = WelcomeState(),
            onEvent = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun LightPreview() {
    PreviewContextConfigurationEffect()
    OpenSimmerTheme {
        CompactWelcome(state = WelcomeState(), onEvent = {})
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO, wallpaper = 1)
@Composable
private fun DynamicDarkPreview() {
    PreviewContextConfigurationEffect()
    OpenSimmerTheme(dynamicColor = true, darkTheme = true) {
        CompactWelcome(state = WelcomeState(), onEvent = {})
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun DarkPreview() {
    PreviewContextConfigurationEffect()
    OpenSimmerTheme(darkTheme = true) {
        CompactWelcome(state = WelcomeState(), onEvent = {})
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun LoadingPreview() {
    PreviewContextConfigurationEffect()
    OpenSimmerTheme {
        CompactWelcome(state = WelcomeState(isLoading = true), onEvent = {})
    }
}
