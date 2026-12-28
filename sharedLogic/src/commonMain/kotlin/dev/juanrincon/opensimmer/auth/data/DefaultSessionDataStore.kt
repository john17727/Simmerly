package dev.juanrincon.opensimmer.auth.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class DefaultSessionDataStore(private val preferences: DataStore<Preferences>) : SessionDataStore {
    override suspend fun setServerAddress(address: String) {
        preferences.edit { store -> store[stringPreferencesKey(SERVER_ADDRESS_KEY)] = address }
    }

    override suspend fun getServerAddress(): String? =
        preferences.data.first()[stringPreferencesKey(SERVER_ADDRESS_KEY)]

    override suspend fun getToken(): String? =
        preferences.data.first()[stringPreferencesKey(TOKEN_KEY)]

    override suspend fun setToken(token: String, refreshAt: Long?) {
        preferences.edit { store ->
            store[stringPreferencesKey(TOKEN_KEY)] = token
            val key = longPreferencesKey(TOKEN_REFRESH_AT_KEY)
            if (refreshAt == null) store.remove(key) else store[key] = refreshAt
        }
    }

    override suspend fun getTokenRefreshAt(): Long? =
        preferences.data.first()[longPreferencesKey(TOKEN_REFRESH_AT_KEY)]

    override suspend fun startSession(address: String, token: String, refreshAt: Long?, method: LoginMethod) {
        preferences.edit { store ->
            store[stringPreferencesKey(SERVER_ADDRESS_KEY)] = address
            store[stringPreferencesKey(TOKEN_KEY)] = token
            val key = longPreferencesKey(TOKEN_REFRESH_AT_KEY)
            if (refreshAt == null) store.remove(key) else store[key] = refreshAt
            store[stringPreferencesKey(LOGIN_METHOD_KEY)] = method.name
            store.remove(stringPreferencesKey(USER_ID_KEY))
        }
    }

    override suspend fun getLoginMethod(): LoginMethod? =
        preferences.data.first()[stringPreferencesKey(LOGIN_METHOD_KEY)]
            ?.let { stored -> LoginMethod.entries.firstOrNull { it.name == stored } }

    override suspend fun getUserId(): String? =
        preferences.data.first()[stringPreferencesKey(USER_ID_KEY)]

    override suspend fun setUserId(id: String) {
        preferences.edit { store -> store[stringPreferencesKey(USER_ID_KEY)] = id }
    }

    override fun isAuthenticated(): Flow<AuthState> = preferences.data.map { preferences ->
        if (preferences[stringPreferencesKey(TOKEN_KEY)].isNullOrBlank()) {
            AuthState.Unauthenticated
        } else {
            AuthState.Authenticated
        }
    }

    override suspend fun clear() {
        preferences.edit { store ->
            store[stringPreferencesKey(TOKEN_KEY)] = ""
            store.remove(stringPreferencesKey(USER_ID_KEY))
            store.remove(longPreferencesKey(TOKEN_REFRESH_AT_KEY))
            store.remove(stringPreferencesKey(LOGIN_METHOD_KEY))
        }
    }

    override fun observeServerAddress(): Flow<String?> =
        preferences.data.map { preferences -> preferences[stringPreferencesKey(SERVER_ADDRESS_KEY)] }
            .distinctUntilChanged()

    companion object Companion {
        const val TOKEN_KEY = "token"
        const val TOKEN_REFRESH_AT_KEY = "token_refresh_at"
        const val SERVER_ADDRESS_KEY = "server_address"
        const val USER_ID_KEY = "user_id"
        const val LOGIN_METHOD_KEY = "login_method"
    }
}