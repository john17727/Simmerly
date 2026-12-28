package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState

@Composable
internal fun CompactWelcome(
    state: WelcomeState,
    onEvent: (WelcomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val tint = welcomeTint()
    val surface = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to tint, 0.4f to tint, 0.72f to surface, 1f to surface))
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.imePadding()) },
        ) { innerPadding ->
            // Scrolls once the keyboard, or the open credential form, leaves too little room, while
            // still filling the screen (so the weighted spacers keep centering the form) otherwise.
            BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WelcomeCollageCompact(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).graphicsLayer()
                    )
                    Header(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    SignInForm(state, onEvent, modifier = Modifier.fillMaxWidth().padding(16.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()))
                }
            }
        }
    }
}
