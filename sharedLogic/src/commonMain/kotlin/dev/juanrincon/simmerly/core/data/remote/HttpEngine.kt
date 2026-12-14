package dev.juanrincon.simmerly.core.data.remote

import io.ktor.client.engine.HttpClientEngine

internal expect fun getPlatformEngine(): HttpClientEngine
