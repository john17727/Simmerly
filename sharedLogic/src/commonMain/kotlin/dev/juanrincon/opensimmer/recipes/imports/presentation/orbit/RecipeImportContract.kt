package dev.juanrincon.opensimmer.recipes.imports.presentation.orbit

import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportOptions
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay

/**
 * [jobId] opens an import that is already running, waiting or failed, from its card. [drop] fills
 * the form in with what was dragged onto the window.
 */
data class RecipeImportArgs(
    val way: ImportWay,
    val url: String? = null,
    val jobId: String? = null,
    val drop: ImportDrop? = null,
)

/** What the group's AI providers allow. */
data class ImportAi(
    /** False until the group is known, so the screens don't flash "Set up AI". */
    val loaded: Boolean = false,
    val enabled: Boolean = false,
    val canReadPhotos: Boolean = false,
    val provider: String? = null,
    val photoProvider: String? = null,
    /** May set up AI; everyone else has to ask. */
    val canSetUp: Boolean = false,
)

data class RecipeImportState(
    val way: ImportWay = ImportWay.Link,
    val url: String = "",
    val text: String = "",
    val photos: List<ImportPhoto> = emptyList(),
    val file: ImportFile? = null,
    /** "Anything to add?", for photos and files. */
    val note: String = "",
    /** As typed, one per line. */
    val links: String = "",
    val tags: List<Organizer> = emptyList(),
    val categories: List<Organizer> = emptyList(),
    val tagOptions: List<Organizer> = emptyList(),
    val categoryOptions: List<Organizer> = emptyList(),
    val options: ImportOptions = ImportOptions(),
    /** The device's language, in English, for "Translate to …". */
    val language: String = "",
    val ai: ImportAi = ImportAi(),
    val isOffline: Boolean = false,
    /** Recipes already saved, by the link in [url] or [links] they came from. */
    val existing: Map<String, ExistingRecipe> = emptyMap(),
    /** The import being watched; the form is hidden meanwhile. */
    val job: ImportJob? = null,
    val isSending: Boolean = false,
    /** Why the last try on [way] failed. */
    val error: ImportError? = null,
) {
    val parsedUrl: String? get() = ImportLinks.parse(url)
    val parsedLinks: List<String> get() = ImportLinks.all(links)

    val duplicate: ExistingRecipe? get() = parsedUrl?.let { existing[it] }

    /** The links in the list that are already saved. */
    val duplicates: List<LinkDuplicate>
        get() = parsedLinks.mapNotNull { link -> existing[link]?.let { LinkDuplicate(link, it) } }

    /** Page code and Mealie exports are read without AI. */
    val needsAi: Boolean
        get() = when (way) {
            ImportWay.Link, ImportWay.Several -> false
            ImportWay.Photos -> true
            ImportWay.Text -> text.isNotBlank() && !isPageCode(text)
            ImportWay.File -> file?.let { it.kind == ImportFileKind.Document } ?: false
        }

    /** Whether the translate and organizer switches do anything for what is picked. */
    val showAiOptions: Boolean get() = needsAi && ai.enabled

    val canImport: Boolean
        get() = !isSending && job == null && !isOffline && (!needsAi || ai.enabled) && when (way) {
            ImportWay.Link -> parsedUrl != null
            ImportWay.Photos -> photos.isNotEmpty() && ai.canReadPhotos
            ImportWay.Text -> text.isNotBlank()
            ImportWay.File -> file != null
            ImportWay.Several -> parsedLinks.isNotEmpty()
        }

    /** "No recipe came back" takes the link screen over; the other screens show the error in place. */
    val showLinkFailure: Boolean get() = way == ImportWay.Link && error != null && job == null
}

/** [key] tells two copies of the same photo apart. */
class ImportPhoto(val key: Long, val file: ImportFile)

data class LinkDuplicate(val url: String, val recipe: ExistingRecipe)

enum class ImportFileKind { Page, Archive, Document }

val ImportFile.kind: ImportFileKind
    get() = when (extension) {
        "zip" -> ImportFileKind.Archive
        "html", "htm", "json" -> ImportFileKind.Page
        else -> ImportFileKind.Document
    }

/** HTML or recipe JSON rather than words. */
internal fun isPageCode(text: String): Boolean = text.trimStart().firstOrNull().let { it == '<' || it == '{' || it == '[' }

enum class ImportSwitch { Tags, Categories, Translate, CreateOrganizers }

sealed interface RecipeImportIntent {
    /** "Other ways in": what was typed so far stays. */
    data class WayChanged(val way: ImportWay) : RecipeImportIntent

    data class UrlChanged(val text: String) : RecipeImportIntent
    data class TextChanged(val text: String) : RecipeImportIntent
    data class NoteChanged(val text: String) : RecipeImportIntent
    data class LinksChanged(val text: String) : RecipeImportIntent
    data class PhotosAdded(val files: List<ImportFile>) : RecipeImportIntent
    data class PhotoRemoved(val key: Long) : RecipeImportIntent
    data class FilePicked(val file: ImportFile) : RecipeImportIntent
    data object FileRemoved : RecipeImportIntent

    /** Dragged onto the form: opens the way in that takes it, keeping what was typed. */
    data class Dropped(val drop: ImportDrop) : RecipeImportIntent
    data class SwitchToggled(val switch: ImportSwitch) : RecipeImportIntent
    data class TagToggled(val tag: Organizer) : RecipeImportIntent
    data class CategoryToggled(val category: Organizer) : RecipeImportIntent

    /** "Leave it out", for a link in the list that is already saved. */
    data class LinkRemoved(val url: String) : RecipeImportIntent

    data object ImportClicked : RecipeImportIntent
    data object SaveForLaterClicked : RecipeImportIntent

    /** The page as this device sees it, from "Open the page here". */
    data class PageCaptured(val html: String, val url: String) : RecipeImportIntent

    /** Back from "No recipe came back" to the link. */
    data object ErrorDismissed : RecipeImportIntent

    /** Leaves the import running. */
    data object HideClicked : RecipeImportIntent
}

sealed interface RecipeImportSideEffect {
    data class Imported(val recipeId: String) : RecipeImportSideEffect

    /** Nothing more to do here: hidden, handed over as a list, or saved for later. */
    data object Close : RecipeImportSideEffect
}

data class ImportHubState(
    val jobs: List<ImportJob> = emptyList(),
    val ai: ImportAi = ImportAi(),
)

/** The Recipes tab's side of importing: which ways in to offer, and the cards of running imports. */
sealed interface ImportHubIntent {
    data class Dismissed(val jobId: String) : ImportHubIntent

    /** The app came to the front: waiting links may go through now. */
    data object Resumed : ImportHubIntent
}

data class ImportReportState(
    val isLoading: Boolean = true,
    val report: ImportReport? = null,
    val error: ImportError? = null,
    /** Links sent again from here. */
    val retried: Set<String> = emptySet(),
)

sealed interface ImportReportIntent {
    data object Reload : ImportReportIntent
    data class TryAgain(val url: String) : ImportReportIntent
}
