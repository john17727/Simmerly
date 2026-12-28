package dev.juanrincon.opensimmer.share

import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.data.DefaultSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.isSignedIn
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.imports.data.DataStoreImportPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test

/** The account as the iOS share extension gets it, read back by the app's own stores. */
class SharedAccountTest {

    private val user = User("me", "sam", admin = true, fullName = "Sam Doe", image = "")

    private suspend fun signedIn() = MemoryPreferences().also {
        DefaultSessionDataStore(it).startSession("https://mealie.test", "token", refreshAt = 5, LoginMethod.Password)
        DefaultSessionDataStore(it).setUserId("me")
    }

    @Test
    fun `the session arrives without when to refresh it`() = runTest {
        val app = signedIn()
        app.updateData { it.toMutablePreferences().apply { this[stringPreferencesKey("launch_tab")] = "Recipes" } }

        val sent = Json.encodeToString(SharedAccount.of(app.data.first(), user))
        val shared = Json.decodeFromString<SharedAccount>(sent)
        val extension = MemoryPreferences().apply { replace(shared.toPreferences()) }

        val session = DefaultSessionDataStore(extension)
        assertThat(session.isSignedIn()).isTrue()
        assertThat(session.getServerAddress()).isEqualTo("https://mealie.test")
        assertThat(session.getUserId()).isEqualTo("me")
        assertThat(session.getTokenRefreshAt()).isNull()
        assertThat(extension.data.first()[stringPreferencesKey("launch_tab")]).isNull()
        assertThat(shared.user?.fullName).isEqualTo("Sam Doe")
    }

    @Test
    fun `signing out leaves no session to share`() = runTest {
        val app = signedIn()
        DefaultSessionDataStore(app).clear()
        val shared = SharedAccount.of(app.data.first(), null)
        val extension = MemoryPreferences().apply { replace(shared.toPreferences()) }
        assertThat(DefaultSessionDataStore(extension).isSignedIn()).isFalse()
        assertThat(shared.user).isNull()
    }

    @Test
    fun `only a change to the import switches is sent back`() = runTest {
        val account = SharedAccount.of(signedIn().data.first(), user)
        var sentBack = account
        val extension = MemoryPreferences { sentBack = sentBack.withImportOptions(it) }
        extension.replace(account.toPreferences())

        DefaultSessionDataStore(extension).setToken("other")
        assertThat(sentBack).isEqualTo(account)

        DataStoreImportPreferences(extension).update { it.copy(includeTags = true) }
        assertThat(sentBack.optionsChanged).isTrue()
        assertThat(sentBack.importOptions.includeTags).isTrue()
        assertThat(sentBack.texts).isEqualTo(account.texts)
    }

    @Test
    fun `a new token is still the same account`() {
        val before = SharedAccount.of(mutablePreferencesOf(longPreferencesKey("token_refresh_at") to 1L), user)
        assertThat(before.copy(texts = mapOf("token" to "new")).identity).isEqualTo(before.identity)
    }
}
