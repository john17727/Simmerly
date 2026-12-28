package dev.juanrincon.opensimmer.recipes.imports.data

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.isSignedIn
import dev.juanrincon.opensimmer.auth.domain.observeSignedIn
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.data.query.RecipeQueryParams
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportDao
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportEntity
import dev.juanrincon.opensimmer.recipes.imports.data.local.StoredImportStatus
import dev.juanrincon.opensimmer.recipes.imports.data.remote.ImportReportDto
import dev.juanrincon.opensimmer.recipes.imports.data.remote.RecipeImportNetworkClient
import dev.juanrincon.opensimmer.recipes.imports.data.remote.SendResult
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

internal data class ImportTimings(
    /** Between looks for a recipe whose import lost its connection, and at a list's report. */
    val poll: Duration = 5.seconds,
    /** Between tries at sending the waiting links. */
    val retryWaiting: Duration = 1.minutes,
    /** When an import that lost its connection is given up. */
    val giveUp: Duration = 10.minutes,
)

/**
 * Runs imports in its own [scope]. A job only counts while it is in [jobs]: [reset] (signing out)
 * just empties the list, and whatever was running notices and stops. Nothing is cancelled there,
 * because an expired session resets the caches from inside the very request that found out.
 */
internal class DefaultRecipeImporter(
    private val client: RecipeImportNetworkClient,
    private val recipes: RecipeNetworkClient,
    private val store: ImportedRecipeStore,
    private val database: OpenSimmerDatabase,
    private val session: SessionDataStore,
    private val users: UserRepository,
    private val clock: Clock = Clock.System,
    private val timings: ImportTimings = ImportTimings(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** Where unfinished link imports are kept. */
    private val dao: RecipeImportDao = database.recipeImportDao(),
    /** Imports started outside the app's process, by the iOS share extension, to take over. */
    private val inbox: RecipeImportDao? = null,
    /** Keeps recipes nobody saw arrive, for the app to find and announce. */
    private val handsOver: Boolean = false,
) : RecipeImporter, ResettableCache {

    private val _jobs = MutableStateFlow<List<ImportJob>>(emptyList())
    override val jobs: StateFlow<List<ImportJob>> = _jobs.asStateFlow()

    /** What a job needs besides what its screen shows. */
    private data class Tracking(val serverStartedAt: Instant? = null, val reportId: String? = null)

    private val tracking = MutableStateFlow<Map<String, Tracking>>(emptyMap())
    private val sendingWaiting = Mutex()
    private val storing = Mutex()
    private val takingOver = Mutex()

    override fun start(scope: CoroutineScope) {
        scope.launch {
            session.observeSignedIn().collectLatest { signedIn ->
                if (!signedIn) return@collectLatest
                takeOverShared()
                restore()
                while (true) {
                    sendWaitingLinks()
                    delay(timings.retryWaiting)
                }
            }
        }
    }

    override suspend fun reset() {
        _jobs.value = emptyList()
        tracking.value = emptyMap()
        inbox?.run { getAll().forEach { delete(it.id) } }
    }

    override suspend fun import(source: ImportSource): String {
        require(source !is ImportSource.Several) { "A list of links goes through importSeveral" }
        val job = add(source, ImportPhase.Running())
        scope.launch { run(job.id, source) }
        return job.id
    }

    override suspend fun importSeveral(source: ImportSource.Several): Either<ImportError, String> {
        if (!client.ping()) return ImportError.Unreachable.left()
        return client.sendSeveral(source).map { reportId ->
            val job = add(source, ImportPhase.Running(), Tracking(reportId = reportId))
            scope.launch { followReport(job.id) }
            job.id
        }
    }

    override suspend fun saveForLater(link: ImportSource.Link): String = add(link, ImportPhase.Waiting).id

    override fun sendWaiting() {
        scope.launch {
            if (takeOverShared()) restore()
            sendWaitingLinks()
        }
    }

    override suspend fun dismiss(jobId: String) = storing.withLock {
        _jobs.update { jobs -> jobs.filterNot { it.id == jobId } }
        tracking.update { it - jobId }
        dao.delete(jobId)
    }

    override suspend fun isServerReachable(): Boolean = client.ping()

    override suspend fun findExisting(url: String): ExistingRecipe? {
        val key = ImportLinks.key(url)
        val hostAndPath = ImportLinks.hostAndPath(url)
        if (hostAndPath.isEmpty()) return null
        val host = session.getServerAddress()
        database.recipeDao().getFromAddress(hostAndPath).firstOrNull { ImportLinks.key(it.originalUrl) == key }
            ?.let { return ExistingRecipe(it.id, it.name, recipeImageUrl(host, it.id, it.image), it.createdAt) }
        // The device only has the recipes scrolled past so far. A quote would end the filter's text.
        val filter = "org_url LIKE \"%${hostAndPath.replace('"', '_')}%\""
        return newest(filter)?.firstOrNull { it.orgURL?.let(ImportLinks::key) == key }?.let {
            ExistingRecipe(it.id, it.name, recipeImageUrl(host, it.id, it.image), parseServerTime(it.createdAt) ?: clock.now())
        }
    }

    override suspend fun report(reportId: String): Either<ImportError, ImportReport> {
        _jobs.value.firstNotNullOfOrNull { (it.phase as? ImportPhase.Finished)?.report?.takeIf { r -> r.id == reportId } }
            ?.let { return it.right() }
        return client.report(reportId).map { read(it) }
    }

    /** Sends one import. Returns false when the server didn't answer, so nothing was sent. */
    private suspend fun run(id: String, source: ImportSource, wasWaiting: Boolean = false): Boolean {
        fun unreachable() = if (wasWaiting) ImportPhase.Waiting else ImportPhase.Failed(ImportError.Unreachable)
        if (!client.ping()) {
            setPhase(id, unreachable())
            return false
        }
        // Dismissed or signed out while the server was asked: don't start something nobody wants.
        if (!isLive(id)) return true
        if (wasWaiting) setPhase(id, ImportPhase.Running())
        val result = client.send(
            source = source,
            onStarted = { time -> track(id) { copy(serverStartedAt = time) } },
            onProgress = { message -> showProgress(id, message) },
        )
        when (result) {
            is SendResult.Done -> finish(id, result.slug)
            is SendResult.Failed -> {
                val unsent = result.error == ImportError.Unreachable
                setPhase(id, if (unsent) unreachable() else ImportPhase.Failed(result.error))
                return !unsent
            }
            SendResult.Dropped -> {
                setPhase(id, ImportPhase.Reconnecting)
                scope.launch { recover(id) }
            }
        }
        return true
    }

    /** The recipe exists by now, so failing to download it only means trying again. */
    private suspend fun finish(id: String, slug: String) {
        var tries = 0
        while (isLive(id)) {
            val recipe = store.addBySlug(slug).getOrNull()
            if (recipe != null) return setPhase(id, ImportPhase.Done(recipe))
            if (++tries == 2) setPhase(id, ImportPhase.Reconnecting)
            if (client.ping() && tries >= FETCH_TRIES) return setPhase(id, ImportPhase.Failed(ImportError.Lost))
            delay(timings.poll)
        }
    }

    /**
     * Looks for the recipe of an import whose answer was lost. Giving up takes one good look after
     * the time is over, so a phone that was offline all along still finds it.
     */
    private suspend fun recover(id: String) {
        while (true) {
            val job = _jobs.value.firstOrNull { it.id == id } ?: return
            val overdue = clock.now() - job.startedAt >= timings.giveUp
            val recent = newest()
            if (recent != null) {
                recent.madeBy(job)?.let { return finish(id, it.slug) }
                if (overdue) return setPhase(id, ImportPhase.Failed(ImportError.Lost))
            }
            delay(timings.poll)
        }
    }

    /**
     * The recipe [job] made: from the same address, or for an import without one, the only recipe
     * this user has added since.
     */
    private suspend fun List<RecipeSummaryDto>.madeBy(job: ImportJob): RecipeSummaryDto? {
        val since = (tracking.value[job.id]?.serverStartedAt ?: job.startedAt) - CLOCK_MARGIN
        val taken = _jobs.value.mapNotNull { (it.phase as? ImportPhase.Done)?.recipe?.id }
        val new = filter { it.id !in taken && (parseServerTime(it.createdAt) ?: Instant.DISTANT_PAST) >= since }
        val url = when (val source = job.source) {
            is ImportSource.Link -> source.url
            is ImportSource.Page -> source.url
            else -> null
        }
        if (url != null) {
            val key = ImportLinks.key(url)
            return new.firstOrNull { it.orgURL?.let(ImportLinks::key) == key }
        }
        val user = users.currentUserId().getOrNull() ?: return null
        return new.singleOrNull { it.userId == user }
    }

    private suspend fun followReport(id: String) {
        while (true) {
            val job = _jobs.value.firstOrNull { it.id == id } ?: return
            val reportId = tracking.value[id]?.reportId ?: return
            val links = (job.source as? ImportSource.Several)?.links?.size ?: 1
            val overdue = clock.now() - job.startedAt >= timings.giveUp + 1.minutes * links
            client.report(reportId).fold(
                ifLeft = { error ->
                    if (error != ImportError.Unreachable) return setPhase(id, ImportPhase.Failed(ImportError.Lost))
                },
                ifRight = { report ->
                    if (!report.inProgress) {
                        val finished = read(report)
                        return setPhase(id, ImportPhase.Finished(finished))
                    }
                    // A server that restarted midway never closes its report.
                    if (overdue) return setPhase(id, ImportPhase.Failed(ImportError.Lost))
                },
            )
            delay(timings.poll)
        }
    }

    /** The report with its recipes, which also go into the cache. */
    private suspend fun read(report: ImportReportDto): ImportReport {
        val since = report.timestamp?.let(::parseServerTime)?.minus(CLOCK_MARGIN)
        val host = session.getServerAddress()
        val new = if (since == null || report.entries.none { it.success }) emptyList()
        else newest(perPage = report.entries.size + PAGE_SIZE).orEmpty()
            .filter { (parseServerTime(it.createdAt) ?: Instant.DISTANT_PAST) >= since }
        if (new.isNotEmpty()) store.addSummaries(new)
        return report.toDomain(new.map { ImportedRecipe(it.id, it.name, recipeImageUrl(host, it.id, it.image)) })
    }

    /** The newest recipes on the server, or null when it can't be asked. */
    private suspend fun newest(filter: String? = null, perPage: Int = PAGE_SIZE): List<RecipeSummaryDto>? =
        recipes.getRecipePage(
            RecipeQueryParams("created_at", "desc", paginationSeed = null, queryFilter = filter, cookbook = null, search = null),
            page = 1,
            perPage = perPage,
        ).getOrNull()?.items

    /** Oldest first, one at a time, stopping at the first sign that the server is gone. */
    private suspend fun sendWaitingLinks() {
        if (!sendingWaiting.tryLock()) return
        try {
            val waiting = _jobs.value.filter { it.phase == ImportPhase.Waiting }.sortedBy { it.startedAt }
            for ([id, source] in waiting) {
                if (!isLive(id)) continue
                // The wait doesn't count towards giving up.
                _jobs.update { jobs -> jobs.map { if (it.id == id) it.copy(startedAt = clock.now()) else it } }
                if (!run(id, source, wasWaiting = true)) break
            }
        } finally {
            sendingWaiting.unlock()
        }
    }

    /**
     * Moves the imports left in the [inbox] to this device's list, for [restore] to pick up. One
     * can be here already, taken over while it was still running there: then only its failure is news.
     */
    private suspend fun takeOverShared(): Boolean = takingOver.withLock {
        val shared = inbox?.getAll().orEmpty()
        if (shared.isEmpty() || !session.isSignedIn()) return false
        for (row in shared) {
            if (!isLive(row.id)) dao.upsert(row)
            else if (row.status == StoredImportStatus.Failed.name) setPhase(row.id, row.toJob().phase)
            inbox?.delete(row.id)
        }
        return true
    }

    private suspend fun restore() {
        val stored = dao.getAll().filterNot { isLive(it.id) }
        if (stored.isEmpty()) return
        tracking.update { it + stored.associate { row -> row.id to row.toTracking() } }
        val restored = stored.map { it.toJob() }
        _jobs.update { jobs -> (jobs + restored).distinctBy { it.id } }
        restored.filter { it.phase == ImportPhase.Reconnecting || it.phase is ImportPhase.Running }.forEach { job ->
            scope.launch { if (job.source is ImportSource.Several) followReport(job.id) else recover(job.id) }
        }
    }

    private suspend fun add(source: ImportSource, phase: ImportPhase, tracked: Tracking = Tracking()): ImportJob {
        val job = ImportJob(Uuid.random().toString(), source, clock.now(), phase)
        tracking.update { it + (job.id to tracked) }
        _jobs.update { listOf(job) + it }
        save(job.id)
        return job
    }

    private fun isLive(id: String): Boolean = _jobs.value.any { it.id == id }

    private suspend fun setPhase(id: String, phase: ImportPhase) {
        _jobs.update { jobs -> jobs.map { if (it.id == id) it.copy(phase = phase) else it } }
        save(id)
    }

    /** Only for watching: progress isn't stored. */
    private fun showProgress(id: String, message: String) = _jobs.update { jobs ->
        jobs.map { job ->
            if (job.id != id) return@map job
            val last = job.phase as? ImportPhase.Running
            if (last?.message == message) return@map job
            job.copy(phase = ImportPhase.Running(message, last?.finished.orEmpty() + listOfNotNull(last?.message)))
        }
    }

    private suspend fun track(id: String, change: Tracking.() -> Tracking) {
        tracking.update { all -> all[id]?.let { all + (id to it.change()) } ?: all }
        save(id)
    }

    /** Copies a job to the device, or takes it off once there is nothing left to pick up. */
    private suspend fun save(id: String) = storing.withLock {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return@withLock
        val row = job.toEntity(tracking.value[id] ?: Tracking())
        if (row != null) dao.upsert(row) else dao.delete(id)
    }

    private fun ImportJob.toEntity(tracked: Tracking): RecipeImportEntity? {
        val links = when (source) {
            is ImportSource.Link -> listOf(source.url)
            is ImportSource.Several -> source.links
            else -> return null
        }
        val status = when (phase) {
            ImportPhase.Waiting -> StoredImportStatus.Waiting
            is ImportPhase.Running, ImportPhase.Reconnecting -> StoredImportStatus.Running
            // The server keeps the report: asking for it again brings the results back.
            is ImportPhase.Finished -> StoredImportStatus.Running
            is ImportPhase.Failed -> StoredImportStatus.Failed
            is ImportPhase.Done -> if (handsOver) StoredImportStatus.Running else return null
        }
        return RecipeImportEntity(
            id = id,
            status = status.name,
            links = links.joinToString("\n"),
            includeTags = (source as? ImportSource.Link)?.includeTags ?: false,
            includeCategories = (source as? ImportSource.Link)?.includeCategories ?: false,
            reportId = tracked.reportId,
            error = (phase as? ImportPhase.Failed)?.error?.toCode(),
            startedAt = startedAt.toEpochMilliseconds(),
            serverStartedAt = tracked.serverStartedAt?.toEpochMilliseconds(),
        )
    }

    private fun RecipeImportEntity.toTracking() =
        Tracking(serverStartedAt?.let(Instant::fromEpochMilliseconds), reportId)

    private fun RecipeImportEntity.toJob() = ImportJob(
        id = id,
        source = if (reportId != null) ImportSource.Several(links.lines())
        else ImportSource.Link(links, includeTags, includeCategories),
        startedAt = Instant.fromEpochMilliseconds(startedAt),
        phase = when (status) {
            StoredImportStatus.Waiting.name -> ImportPhase.Waiting
            StoredImportStatus.Failed.name -> ImportPhase.Failed(importErrorFromCode(error))
            else -> if (reportId != null) ImportPhase.Running() else ImportPhase.Reconnecting
        },
    )

    private companion object {
        const val PAGE_SIZE = 20
        const val FETCH_TRIES = 5

        /** A `Date` header has no fractions of a second. */
        val CLOCK_MARGIN = 2.seconds
    }
}

private val ERROR_CODES = mapOf(
    "unreachable" to ImportError.Unreachable,
    "no-recipe" to ImportError.NoRecipe,
    "site-unreachable" to ImportError.SiteUnreachable,
    "too-large" to ImportError.TooLarge,
    "not-allowed" to ImportError.NotAllowed,
    "unsupported" to ImportError.Unsupported,
    "lost" to ImportError.Lost,
)

internal fun ImportError.toCode(): String = when (this) {
    is ImportError.Rejected -> "rejected:${message.orEmpty()}"
    else -> ERROR_CODES.entries.first { it.value == this }.key
}

internal fun importErrorFromCode(code: String?): ImportError =
    ERROR_CODES[code] ?: ImportError.Rejected(code?.substringAfter(':', "")?.takeIf { it.isNotEmpty() })
