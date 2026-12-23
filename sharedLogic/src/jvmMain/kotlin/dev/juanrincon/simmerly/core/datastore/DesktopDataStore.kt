package dev.juanrincon.simmerly.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.tracktion.core.data.datastore.createDataStore
import app.tracktion.core.data.datastore.dataStoreFileName
import dev.juanrincon.simmerly.core.local.desktopDataDirectory

fun createDesktopDataStore(): DataStore<Preferences> = createDataStore(
    producePath = { desktopDataDirectory().resolve(dataStoreFileName).absolutePath }
)
