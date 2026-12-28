package dev.juanrincon.opensimmer.auth

import dev.juanrincon.opensimmer.auth.data.PendingSso
import dev.juanrincon.opensimmer.auth.data.PendingSsoStore

internal class FakePendingSsoStore : PendingSsoStore {
    var pending: PendingSso? = null

    override suspend fun get(): PendingSso? = pending

    override suspend fun set(pending: PendingSso) {
        this.pending = pending
    }

    override suspend fun clear() {
        pending = null
    }
}
