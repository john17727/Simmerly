package dev.juanrincon.opensimmer.core.presentation

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import java.util.WeakHashMap

/** How many composables are holding each view awake; the flag clears when the last one leaves. */
private val holders = WeakHashMap<View, Int>()

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        holders[view] = (holders[view] ?: 0) + 1
        view.keepScreenOn = true
        onDispose {
            val left = (holders[view] ?: 1) - 1
            if (left > 0) {
                holders[view] = left
            } else {
                holders.remove(view)
                view.keepScreenOn = false
            }
        }
    }
}
