package dev.juanrincon.opensimmer.core.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.java.Java

internal actual fun getPlatformEngine(): HttpClientEngine = Java.create()