package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import dev.juanrincon.opensimmer.theme.OpenSimmer
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.welcome_tagline
import opensimmer.shared.generated.resources.welcome_title

/** Window width from which the sign-in screen uses the desktop design rather than the foldable one. */
private const val DESKTOP_MIN_WIDTH_DP = 1200

@Composable
fun WelcomeScreen(
    state: WelcomeState,
    onEvent: (WelcomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.isLoading, state.isSigningIn) {
        if (state.isLoading || state.isSigningIn) {
            keyboardController?.hide()
        }
    }
    if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)) {
        ExpandedWelcome(
            state = state,
            onEvent = onEvent,
            desktop = windowSizeClass.isWidthAtLeastBreakpoint(DESKTOP_MIN_WIDTH_DP),
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
    } else {
        CompactWelcome(state, onEvent, modifier = modifier, snackbarHostState = snackbarHostState)
    }
}

@Composable
internal fun Header(modifier: Modifier = Modifier, large: Boolean = false) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            text = stringResource(Res.string.welcome_title),
            style = if (large) {
                MaterialTheme.typography.displayLarge
            } else {
                MaterialTheme.typography.displayMedium.copy(letterSpacing = (-0.5).sp)
            },
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(Res.string.welcome_tagline),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = if (large) 22.sp else 18.sp,
                lineHeight = if (large) 28.sp else 26.sp
            ),
            textAlign = TextAlign.Center,
            color = sageTextColor()
        )
    }
}

/**
 * The design's sage text only reads on white; dark theme needs the light sage. Derived from the
 * scheme so it also tracks an explicit darkTheme override and dynamic color.
 */
@Composable
internal fun sageTextColor(): Color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
    OpenSimmer.HerbSageDark
} else {
    MaterialTheme.colorScheme.tertiary
}

/** The faint accent wash the sign-in screen fades out of. */
@Composable
internal fun welcomeTint(): Color = lerp(
    MaterialTheme.colorScheme.surface,
    MaterialTheme.colorScheme.primaryContainer,
    0.4f,
)
