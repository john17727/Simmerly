package dev.juanrincon.simmerly.core.data.remote

import io.ktor.client.engine.HttpClientEngine

expect fun getPlatformEngine(): HttpClientEngine
