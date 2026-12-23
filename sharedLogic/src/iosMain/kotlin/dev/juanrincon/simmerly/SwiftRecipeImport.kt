@file:Suppress("unused") // Used from Swift

package dev.juanrincon.simmerly

import dev.juanrincon.simmerly.di.toByteArray
import dev.juanrincon.simmerly.di.toNSData
import dev.juanrincon.simmerly.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.simmerly.recipes.imports.domain.ImportFile
import dev.juanrincon.simmerly.recipes.imports.domain.ImportReport
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.kind
import platform.Foundation.NSData

/*
 * Recipe import for Swift. Being in the root package, the extensions arrive as Swift extensions on
 * their receivers.
 */

object IosImportFiles {
    fun from(data: NSData, name: String): ImportFile = ImportFile(name, data.toByteArray())
}

val ImportFile.data: NSData get() = bytes.toNSData()
val ImportFile.size: Int get() = bytes.size
val ImportFile.isArchive: Boolean get() = kind == ImportFileKind.Archive

/** Seconds since 1970. */
val ExistingRecipe.addedAtSeconds: Double get() = addedAt.toEpochMilliseconds() / 1000.0
val ImportReport.startedAtSeconds: Double? get() = startedAt?.let { it.toEpochMilliseconds() / 1000.0 }
