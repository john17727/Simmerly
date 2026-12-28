package dev.juanrincon.opensimmer.core

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase

internal fun buildTestDatabase(): OpenSimmerDatabase =
    Room.inMemoryDatabaseBuilder<OpenSimmerDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
