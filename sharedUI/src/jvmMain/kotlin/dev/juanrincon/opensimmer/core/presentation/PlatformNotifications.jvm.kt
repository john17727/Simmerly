package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
actual fun rememberIs24HourClock(): Boolean = remember {
    val pattern = (DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()) as? SimpleDateFormat)?.toPattern()
    pattern?.contains('H') ?: false
}

@Composable
actual fun rememberNotificationPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onResult)
    return remember { { callback(true) } }
}
