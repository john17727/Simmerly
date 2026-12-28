package dev.juanrincon.opensimmer.core.data.local

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase

internal fun getDatabaseBuilder(context: Context): RoomDatabase.Builder<OpenSimmerDatabase> {
    val appContext = context.applicationContext
    val dbFile = appContext.getDatabasePath("opensimmer.db")
    return Room.databaseBuilder<OpenSimmerDatabase>(
        context = appContext,
        name = dbFile.absolutePath
    )
}