package dev.juanrincon.opensimmer.recipes.imports.domain

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Every import on this device. Jobs belong to the app, not to a screen, so closing the screen that
 * started one leaves it running. Links also survive the app closing.
 */
interface RecipeImporter {
    /** Newest first. */
    val jobs: StateFlow<List<ImportJob>>

    /** Picks up where the last run stopped and keeps sending waiting links, as long as [scope] lives. */
    fun start(scope: CoroutineScope)

    /** Starts an import and returns its job's id at once. For several links use [importSeveral]. */
    suspend fun import(source: ImportSource): String

    /** Hands the server a list. Returns the job's id once the server has taken it. */
    suspend fun importSeveral(source: ImportSource.Several): Either<ImportError, String>

    /** Keeps a link until the server can be reached. */
    suspend fun saveForLater(link: ImportSource.Link): String

    /** Tries the waiting links now, for when the app comes back to the front. */
    fun sendWaiting()

    /** Forgets a job. One that is running finishes on the server regardless. */
    suspend fun dismiss(jobId: String)

    suspend fun isServerReachable(): Boolean

    /** A recipe already saved from [url]; null too when that can't be checked. */
    suspend fun findExisting(url: String): ExistingRecipe?

    suspend fun report(reportId: String): Either<ImportError, ImportReport>
}

interface ImportPreferences {
    fun observe(): Flow<ImportOptions>
    suspend fun update(transform: (ImportOptions) -> ImportOptions)
}
