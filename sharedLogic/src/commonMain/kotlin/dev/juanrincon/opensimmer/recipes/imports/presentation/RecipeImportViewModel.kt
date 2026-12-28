package dev.juanrincon.opensimmer.recipes.imports.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.core.utils.deviceLanguage
import dev.juanrincon.opensimmer.profile.domain.GroupRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerRepository
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.recipes.imports.domain.way
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportPhoto
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportSwitch
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportSideEffect
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportState
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.isPageCode
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.kind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.blockingIntent
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Duration.Companion.milliseconds

private typealias ImportSyntax = Syntax<RecipeImportState, RecipeImportSideEffect>

/**
 * Every way of importing a recipe. They share one state, so "Other ways in" keeps what was typed.
 * The import itself belongs to [RecipeImporter]: this only watches it, and leaving is harmless.
 */
class RecipeImportViewModel(
    private val args: RecipeImportArgs,
    private val importer: RecipeImporter,
    private val group: GroupRepository,
    private val profile: ProfileRepository,
    private val organizers: OrganizerRepository,
    private val preferences: ImportPreferences,
    /** What was typed, for when the system closes the app in the background. */
    private val saved: SavedStateHandle = SavedStateHandle(),
    private val duplicateCheckMillis: Long = DUPLICATE_CHECK_MILLIS,
    private val onlineCheckMillis: Long = ONLINE_CHECK_MILLIS,
) : OrbitContainerHost<RecipeImportState, RecipeImportState, RecipeImportSideEffect>, ViewModel() {

    // Before the container, whose first state may already number photos.
    private var nextPhotoKey = 0L

    override val container: OrbitContainer<RecipeImportState, RecipeImportState, RecipeImportSideEffect> =
        orbitContainer(initialState = initialState()) {
            openJob()
            observeAi()
            observeOptions()
            observeOrganizers()
            checkConnection()
            checkDuplicates()
            intent { group.refresh() }
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<RecipeImportState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<RecipeImportSideEffect> get() = container.sideEffectFlow

    private var duplicateJob: Job? = null
    private var onlineJob: Job? = null
    private var watchJob: Job? = null

    /** The waiting link this was opened from, replaced by whatever is done with it here. */
    private var openedWaiting: String? = null

    /** Links already asked about; a null value means no recipe came from it. */
    private val checked = mutableMapOf<String, ExistingRecipe?>()

    private fun initialState() = RecipeImportState(
        way = saved.get<String>(KEY_WAY)?.let { name -> ImportWay.entries.firstOrNull { it.name == name } } ?: args.way,
        url = saved[KEY_URL] ?: (args.drop as? ImportDrop.Link)?.url ?: args.url.orEmpty(),
        photos = (args.drop as? ImportDrop.Photos)?.files.orEmpty().map { ImportPhoto(nextPhotoKey++, it) },
        file = (args.drop as? ImportDrop.Document)?.file,
        text = saved[KEY_TEXT] ?: "",
        note = saved[KEY_NOTE] ?: "",
        links = saved[KEY_LINKS] ?: "",
        language = deviceLanguage().name,
    )

    fun onEvent(event: RecipeImportIntent) {
        when (event) {
            is RecipeImportIntent.WayChanged -> intent {
                saved[KEY_WAY] = event.way.name
                reduce { state.copy(way = event.way, error = null) }
            }
            // Typed text is applied before returning, or the cursor jumps in the field.
            is RecipeImportIntent.UrlChanged -> {
                type(KEY_URL, event.text) { copy(url = it, error = null) }
                checkDuplicates()
            }
            is RecipeImportIntent.TextChanged -> type(KEY_TEXT, event.text) { copy(text = it, error = null) }
            is RecipeImportIntent.NoteChanged -> type(KEY_NOTE, event.text) { copy(note = it) }
            is RecipeImportIntent.LinksChanged -> {
                type(KEY_LINKS, event.text) { copy(links = it, error = null) }
                checkDuplicates()
            }
            is RecipeImportIntent.LinkRemoved -> {
                val key = ImportLinks.key(event.url)
                val left = stateFlow.value.links.lines()
                    .filterNot { line -> ImportLinks.first(line)?.let(ImportLinks::key) == key }
                type(KEY_LINKS, left.joinToString("\n")) { copy(links = it) }
            }
            is RecipeImportIntent.PhotosAdded -> intent {
                val added = event.files.map { ImportPhoto(nextPhotoKey++, it) }
                reduce { state.copy(photos = state.photos + added, error = null) }
            }
            is RecipeImportIntent.PhotoRemoved -> intent {
                reduce { state.copy(photos = state.photos.filterNot { it.key == event.key }) }
            }
            is RecipeImportIntent.FilePicked -> intent { reduce { state.copy(file = event.file, error = null) } }
            RecipeImportIntent.FileRemoved -> intent { reduce { state.copy(file = null, error = null) } }
            is RecipeImportIntent.Dropped -> dropped(event.drop)
            is RecipeImportIntent.SwitchToggled -> intent {
                preferences.update {
                    when (event.switch) {
                        ImportSwitch.Tags -> it.copy(includeTags = !it.includeTags)
                        ImportSwitch.Categories -> it.copy(includeCategories = !it.includeCategories)
                        ImportSwitch.Translate -> it.copy(translate = !it.translate)
                        ImportSwitch.CreateOrganizers -> it.copy(createOrganizers = !it.createOrganizers)
                    }
                }
            }
            is RecipeImportIntent.TagToggled -> intent { reduce { state.copy(tags = state.tags.toggle(event.tag)) } }
            is RecipeImportIntent.CategoryToggled -> intent {
                reduce { state.copy(categories = state.categories.toggle(event.category)) }
            }

            RecipeImportIntent.ImportClicked -> submit()
            RecipeImportIntent.SaveForLaterClicked -> intent {
                val url = state.parsedUrl ?: return@intent
                replaceWaiting()
                importer.saveForLater(state.link(url))
                postSideEffect(RecipeImportSideEffect.Close)
            }
            is RecipeImportIntent.PageCaptured -> intent {
                if (state.job != null || state.isSending) return@intent
                val options = state.options
                send(ImportSource.Page(event.html, event.url, options.includeTags, options.includeCategories))
            }
            RecipeImportIntent.ErrorDismissed -> intent { reduce { state.copy(error = null) } }
            RecipeImportIntent.HideClicked -> intent {
                watchJob?.cancel()
                postSideEffect(RecipeImportSideEffect.Close)
            }
        }
    }

    private fun dropped(drop: ImportDrop) {
        val current = stateFlow.value
        if (current.job != null || current.isSending) return
        // A link dropped on the list of links joins it.
        if (drop is ImportDrop.Link && current.way == ImportWay.Several) {
            val typed = current.links.trimEnd()
            onEvent(RecipeImportIntent.LinksChanged(if (typed.isEmpty()) drop.url else "$typed\n${drop.url}"))
            return
        }
        when (drop) {
            is ImportDrop.Link -> onEvent(RecipeImportIntent.UrlChanged(drop.url))
            is ImportDrop.Photos -> onEvent(RecipeImportIntent.PhotosAdded(drop.files))
            is ImportDrop.Document -> onEvent(RecipeImportIntent.FilePicked(drop.file))
        }
        // Last, so the form never shows without what was dropped.
        onEvent(RecipeImportIntent.WayChanged(drop.way))
    }

    private fun type(key: String, text: String, change: RecipeImportState.(String) -> RecipeImportState) {
        // The system caps what it saves for every screen together.
        saved[key] = text.takeIf { it.length <= SAVED_TEXT_LIMIT }
        blockingIntent { reduce { state.change(text) } }
    }

    private fun submit() = intent {
        if (!state.canImport) return@intent
        val current = state
        if (current.way == ImportWay.Several) {
            reduce { state.copy(isSending = true, error = null) }
            val result = importer.importSeveral(
                ImportSource.Several(current.parsedLinks, current.tags, current.categories)
            )
            reduce { state.copy(isSending = false) }
            result.fold(
                ifLeft = { showError(it) },
                ifRight = { postSideEffect(RecipeImportSideEffect.Close) },
            )
        } else {
            current.source()?.let { send(it) }
        }
    }

    private fun RecipeImportState.link(url: String) =
        ImportSource.Link(url, options.includeTags, options.includeCategories)

    private fun RecipeImportState.source(): ImportSource? = when (way) {
        ImportWay.Link -> parsedUrl?.let { link(it) }
        ImportWay.Photos -> ai(note, photos = photos.map { it.file })
        ImportWay.Text -> if (isPageCode(text)) ImportSource.Page(text.trim()) else ai(text)
        ImportWay.File -> file?.let { file ->
            when (file.kind) {
                ImportFileKind.Archive -> ImportSource.Archive(file)
                ImportFileKind.Page -> ImportSource.Page(file.bytes.decodeToString())
                ImportFileKind.Document -> ai(note, documents = listOf(file))
            }
        }
        ImportWay.Several -> null
    }

    private fun RecipeImportState.ai(
        text: String,
        photos: List<ImportFile> = emptyList(),
        documents: List<ImportFile> = emptyList(),
    ) = ImportSource.Ai(
        text = text.trim(),
        photos = photos,
        documents = documents,
        translateTo = language.takeIf { options.translate },
        createOrganizers = options.createOrganizers,
    )

    private suspend fun ImportSyntax.send(source: ImportSource) {
        reduce { state.copy(isSending = true, error = null) }
        replaceWaiting()
        val id = importer.import(source)
        reduce { state.copy(job = importer.jobs.value.firstOrNull { it.id == id }, isSending = false) }
        watch(id)
    }

    /** Follows a job to its end. What it ends with is shown here, so its card isn't needed. */
    private fun watch(id: String) {
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            importer.jobs.collect { jobs ->
                val job = jobs.firstOrNull { it.id == id }
                when (val phase = job?.phase) {
                    is ImportPhase.Done -> {
                        watchJob?.cancel()
                        intent {
                            importer.dismiss(id)
                            postSideEffect(RecipeImportSideEffect.Imported(phase.recipe.id))
                        }
                    }
                    is ImportPhase.Failed -> {
                        watchJob?.cancel()
                        intent {
                            importer.dismiss(id)
                            reduce { state.copy(job = null) }
                            showError(phase.error)
                        }
                    }
                    null -> intent { if (state.job?.id == id) reduce { state.copy(job = null) } }
                    else -> intent { if (state.job?.id == id) reduce { state.copy(job = job) } }
                }
            }
        }
    }

    /** Being offline isn't a failed import: the form says so and offers to keep the link. */
    private suspend fun ImportSyntax.showError(error: ImportError) {
        if (error == ImportError.Unreachable) {
            reduce { state.copy(isOffline = true, error = null) }
            watchForConnection()
        } else {
            reduce { state.copy(error = error) }
        }
    }

    /** Opened from a card: shows the running import, or fills the form with what failed. */
    private fun openJob() = intent {
        val job = args.jobId?.let { id -> importer.jobs.value.firstOrNull { it.id == id } } ?: return@intent
        val filled = state.filledFrom(job.source)
        when (val phase = job.phase) {
            is ImportPhase.Running, ImportPhase.Reconnecting, is ImportPhase.Done -> {
                reduce { filled.copy(job = job) }
                watch(job.id)
            }
            is ImportPhase.Failed -> {
                reduce { filled }
                importer.dismiss(job.id)
                showError(phase.error)
                checkDuplicates()
            }
            ImportPhase.Waiting -> {
                openedWaiting = job.id
                reduce { filled }
                checkDuplicates()
            }
            is ImportPhase.Finished -> reduce { filled }
        }
    }

    private suspend fun replaceWaiting() {
        openedWaiting?.let { importer.dismiss(it) }
        openedWaiting = null
    }

    private fun RecipeImportState.filledFrom(source: ImportSource): RecipeImportState = when (source) {
        is ImportSource.Link -> copy(way = ImportWay.Link, url = source.url)
        is ImportSource.Page -> if (source.url != null) copy(way = ImportWay.Link, url = source.url)
        else copy(way = ImportWay.Text, text = source.data)
        is ImportSource.Ai -> when {
            source.photos.isNotEmpty() ->
                copy(way = ImportWay.Photos, note = source.text, photos = source.photos.map { ImportPhoto(nextPhotoKey++, it) })
            source.documents.isNotEmpty() ->
                copy(way = ImportWay.File, note = source.text, file = source.documents.first())
            else -> copy(way = ImportWay.Text, text = source.text)
        }
        is ImportSource.Archive -> copy(way = ImportWay.File, file = source.file)
        is ImportSource.Several -> copy(
            way = ImportWay.Several,
            links = source.links.joinToString("\n"),
            tags = source.tags,
            categories = source.categories,
        )
    }

    private fun observeAi() = intent {
        observeImportAi(group, profile).collect { ai -> reduce { state.copy(ai = ai) } }
    }

    private fun observeOptions() = intent {
        preferences.observe().collect { options -> reduce { state.copy(options = options) } }
    }

    private fun observeOrganizers() {
        intent { organizers.observeTags().collect { tags -> reduce { state.copy(tagOptions = tags) } } }
        intent { organizers.observeCategories().collect { list -> reduce { state.copy(categoryOptions = list) } } }
    }

    private fun checkConnection() = intent {
        if (!importer.isServerReachable()) {
            reduce { state.copy(isOffline = true) }
            watchForConnection()
        }
    }

    private fun watchForConnection() {
        if (onlineJob?.isActive == true) return
        onlineJob = viewModelScope.launch {
            while (true) {
                delay(onlineCheckMillis.milliseconds)
                if (importer.isServerReachable()) break
            }
            intent { reduce { state.copy(isOffline = false) } }
            checkDuplicates()
        }
    }

    /** Asks, once typing stops, whether the links in the fields are already saved. */
    private fun checkDuplicates() {
        duplicateJob?.cancel()
        duplicateJob = viewModelScope.launch {
            delay(duplicateCheckMillis.milliseconds)
            val current = stateFlow.value
            val links = (listOfNotNull(current.parsedUrl) + current.parsedLinks).distinct().filterNot { it in checked }
            for (link in links) {
                val existing = importer.findExisting(link)
                // Offline, "none found" may only mean the server couldn't be asked.
                if (existing != null || !stateFlow.value.isOffline) checked[link] = existing
                if (existing != null) intent { reduce { state.copy(existing = state.existing + (link to existing)) } }
            }
        }
    }

    private fun List<Organizer>.toggle(organizer: Organizer): List<Organizer> =
        if (any { it.id == organizer.id }) filterNot { it.id == organizer.id } else this + organizer

    private companion object {
        const val DUPLICATE_CHECK_MILLIS = 500L
        const val ONLINE_CHECK_MILLIS = 15_000L
        const val SAVED_TEXT_LIMIT = 50_000
        const val KEY_WAY = "way"
        const val KEY_URL = "url"
        const val KEY_TEXT = "text"
        const val KEY_NOTE = "note"
        const val KEY_LINKS = "links"
    }
}
