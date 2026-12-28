package dev.juanrincon.opensimmer.core.data.remote

import io.ktor.client.engine.HttpClientEngine

internal expect fun getPlatformEngine(): HttpClientEngine
