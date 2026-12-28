package dev.juanrincon.opensimmer.core.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin

internal actual fun getPlatformEngine(): HttpClientEngine = Darwin.create()