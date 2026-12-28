package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.ui.Modifier

inline fun Modifier.ifTrue(condition: Boolean, builder: Modifier.() -> Modifier): Modifier =
    if (condition) {
        builder(this)
    } else {
        this
    }
