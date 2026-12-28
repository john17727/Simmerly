package dev.juanrincon.opensimmer.recipes.imports

import arrow.core.Either
import arrow.core.right
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportOptions
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

class FakeRecipeImporter : RecipeImporter {
    override val jobs = MutableStateFlow<List<ImportJob>>(emptyList())

    val imported = mutableListOf<ImportSource>()
    val savedForLater = mutableListOf<ImportSource.Link>()
    val dismissed = mutableListOf<String>()
    val existing = mutableMapOf<String, ExistingRecipe>()
    val lookups = mutableListOf<String>()
    var reachable = true
    var severalResult: Either<ImportError, String> = "several".right()
    var reportResult: Either<ImportError, ImportReport> = ImportReport("rep", null, false, emptyList()).right()
    var waitingSends = 0

    fun put(source: ImportSource, phase: ImportPhase): String {
        val id = "job-${jobs.value.size + dismissed.size + 1}"
        jobs.update { listOf(ImportJob(id, source, Instant.fromEpochSeconds(0), phase)) + it }
        return id
    }

    fun move(id: String, phase: ImportPhase) =
        jobs.update { all -> all.map { if (it.id == id) it.copy(phase = phase) else it } }

    override fun start(scope: CoroutineScope) = Unit

    override suspend fun import(source: ImportSource): String {
        imported += source
        return put(source, ImportPhase.Running())
    }

    override suspend fun importSeveral(source: ImportSource.Several): Either<ImportError, String> {
        imported += source
        return severalResult
    }

    override suspend fun saveForLater(link: ImportSource.Link): String {
        savedForLater += link
        return put(link, ImportPhase.Waiting)
    }

    override fun sendWaiting() {
        waitingSends++
    }

    override suspend fun dismiss(jobId: String) {
        dismissed += jobId
        jobs.update { all -> all.filterNot { it.id == jobId } }
    }

    override suspend fun isServerReachable(): Boolean = reachable

    override suspend fun findExisting(url: String): ExistingRecipe? {
        lookups += url
        return existing[url]
    }

    override suspend fun report(reportId: String): Either<ImportError, ImportReport> = reportResult
}

class FakeImportPreferences : ImportPreferences {
    val options = MutableStateFlow(ImportOptions())
    override fun observe(): Flow<ImportOptions> = options
    override suspend fun update(transform: (ImportOptions) -> ImportOptions) = options.update(transform)
}
