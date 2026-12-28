package dev.juanrincon.opensimmer.core

import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner

class FakeLocalDataCleaner : LocalDataCleaner {
    var clearCount = 0
        private set

    override suspend fun clearAll() {
        clearCount++
    }
}
