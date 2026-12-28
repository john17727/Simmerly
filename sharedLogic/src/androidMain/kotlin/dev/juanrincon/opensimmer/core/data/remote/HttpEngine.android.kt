package dev.juanrincon.opensimmer.core.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.android.Android

internal actual fun getPlatformEngine(): HttpClientEngine = Android.create()