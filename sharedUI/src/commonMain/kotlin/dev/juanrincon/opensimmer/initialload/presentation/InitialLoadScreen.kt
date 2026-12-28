package dev.juanrincon.opensimmer.initialload.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_opensimmer_logo
import opensimmer.shared.generated.resources.opensimmer_logo

@Composable
fun InitialLoadRoute(
    onLoadComplete: () -> Unit,
    viewModel: InitialLoadViewModel = koinViewModel(),
) {
    LaunchedEffect(viewModel.events) {
        viewModel.events.collectLatest { onLoadComplete() }
    }
    InitialLoadScreen()
}

@Composable
internal fun InitialLoadScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(Res.drawable.opensimmer_logo),
            contentDescription = stringResource(Res.string.common_opensimmer_logo),
            modifier = Modifier.sizeIn(100.dp, 100.dp, 150.dp, 150.dp),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
        )
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .padding(top = 32.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}
