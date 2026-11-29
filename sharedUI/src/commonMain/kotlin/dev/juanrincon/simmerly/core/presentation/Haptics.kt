package dev.juanrincon.simmerly.core.presentation

/** Whether this device can give haptic feedback; desktop windows can't, so the setting is hidden. */
expect val supportsHaptics: Boolean
