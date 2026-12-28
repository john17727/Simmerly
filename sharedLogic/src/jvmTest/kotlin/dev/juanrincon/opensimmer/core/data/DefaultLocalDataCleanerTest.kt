package dev.juanrincon.opensimmer.core.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.core.aRecipeEntity
import dev.juanrincon.opensimmer.core.aUserEntity
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class DefaultLocalDataCleanerTest {

    private lateinit var db: OpenSimmerDatabase

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun clearAllEmptiesTheDatabase() = runTest {
        db.recipeDao().upsert(aRecipeEntity(id = "r1"))
        db.userDao().upsert(aUserEntity())
        val cleaner = DefaultLocalDataCleaner(db, emptyList())

        cleaner.clearAll()

        assertThat(db.recipeDao().existsById("r1")).isEqualTo(0)
        assertThat(db.userDao().getById("user-1")).isNull()
    }

    @Test
    fun clearAllResetsEveryRegisteredCache() = runTest {
        val caches = List(2) { CountingCache() }
        val cleaner = DefaultLocalDataCleaner(db, caches)

        cleaner.clearAll()

        assertThat(caches.map { it.resetCount }).isEqualTo(listOf(1, 1))
    }

    private class CountingCache : ResettableCache {
        var resetCount = 0
        override suspend fun reset() {
            resetCount++
        }
    }
}
