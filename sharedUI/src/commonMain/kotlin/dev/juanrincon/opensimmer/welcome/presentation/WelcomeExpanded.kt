package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.welcome_connected_hint
import opensimmer.shared.generated.resources.welcome_sign_in
import opensimmer.shared.generated.resources.welcome_start_hint

private val DesktopFormPaneWidth = 600.dp
private val MaxFormWidth = 436.dp

/**
 * Collage and title beside the form. The foldable design splits the window down the fold; the
 * desktop one gives the form a fixed pane and the collage whatever is left.
 */
@Composable
internal fun ExpandedWelcome(
    state: WelcomeState,
    onEvent: (WelcomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    desktop: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val tint = welcomeTint()
    val surface = MaterialTheme.colorScheme.surface
    val [tintEnd, surfaceStart] = if (desktop) 0.4f to 0.72f else 0.3f to 0.54f
    Surface(color = surface, modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(0f to tint, tintEnd to tint, surfaceStart to surface, 1f to surface))
                .systemBarsPadding()
                .imePadding()
        ) {
            WelcomePanel(desktop, modifier = Modifier.weight(1f).fillMaxHeight())
            FormPane(
                state = state,
                onEvent = onEvent,
                desktop = desktop,
                snackbarHostState = snackbarHostState,
                modifier = (if (desktop) Modifier.width(DesktopFormPaneWidth) else Modifier.weight(1f))
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun WelcomePanel(desktop: Boolean, modifier: Modifier = Modifier) {
    CenteredScrollingColumn(
        modifier = modifier.clipToBounds(),
        contentModifier = Modifier.padding(vertical = 24.dp),
    ) {
        WelcomeCollageExpanded(desktop, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(if (desktop) 48.dp else 32.dp))
        Header(modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp), large = desktop)
    }
}

@Composable
private fun FormPane(
    state: WelcomeState,
    onEvent: (WelcomeIntent) -> Unit,
    desktop: Boolean,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        // An unfolded foldable in portrait has too little width for the designed gutters.
        val gutter = when {
            desktop -> 96.dp
            maxWidth >= 500.dp -> 76.dp
            else -> 24.dp
        }
        CenteredScrollingColumn(
            modifier = Modifier.fillMaxSize(),
            contentModifier = Modifier.padding(horizontal = gutter, vertical = 32.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = MaxFormWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(Res.string.welcome_sign_in), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = if (state.serverInfo == null) {
                            stringResource(Res.string.welcome_start_hint)
                        } else {
                            stringResource(Res.string.welcome_connected_hint, state.serverAddress.trim())
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SignInForm(state, onEvent, modifier = Modifier.fillMaxWidth())
            }
        }
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = gutter - 12.dp, vertical = 20.dp)
                .widthIn(max = MaxFormWidth + 24.dp),
        )
    }
}

/** Centers its content vertically, and scrolls once it no longer fits. */
@Composable
private fun CenteredScrollingColumn(
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        Box(modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight), contentAlignment = Alignment.Center) {
            Column(
                modifier = contentModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { content() }
        }
    }
}
