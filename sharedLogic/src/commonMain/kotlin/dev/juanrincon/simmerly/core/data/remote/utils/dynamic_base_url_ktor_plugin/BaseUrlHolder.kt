package dev.juanrincon.simmerly.core.data.remote.utils.dynamic_base_url_ktor_plugin

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile

internal class BaseUrlHolder(private val block: suspend () -> String?) {

    @Volatile
    private var value: String? = null

    private val mutex = Mutex()

    suspend fun loadBaseUrl(): String? {
        if (value != null) return value

        return mutex.withLock {
            value ?: block()?.also { loaded -> value = loaded }
        }
    }
}