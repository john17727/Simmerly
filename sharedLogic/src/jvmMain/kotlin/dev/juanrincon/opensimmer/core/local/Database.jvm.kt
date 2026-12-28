package dev.juanrincon.opensimmer.core.local

import androidx.room3.Room
import androidx.room3.RoomDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase

internal fun getDatabaseBuilder(): RoomDatabase.Builder<OpenSimmerDatabase> =
    Room.databaseBuilder<OpenSimmerDatabase>(
        name = desktopDataDirectory().resolve("opensimmer.db").absolutePath,
    )
