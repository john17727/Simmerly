package dev.juanrincon.simmerly.core.local

import androidx.room3.Room
import androidx.room3.RoomDatabase
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase

internal fun getDatabaseBuilder(): RoomDatabase.Builder<SimmerlyDatabase> =
    Room.databaseBuilder<SimmerlyDatabase>(
        name = desktopDataDirectory().resolve("simmerly.db").absolutePath,
    )
