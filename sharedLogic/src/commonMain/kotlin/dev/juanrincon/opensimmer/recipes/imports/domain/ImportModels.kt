package dev.juanrincon.opensimmer.recipes.imports.domain

import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import kotlin.time.Instant

/** The ways in that have their own screen. */
enum class ImportWay { Link, Photos, Text, File, Several }

/** A picked photo or document, held in memory until it is sent. [name] keeps its extension. */
class ImportFile(val name: String, val bytes: ByteArray) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

/** What an import is made from. */
sealed interface ImportSource {
    /** The server opens the page itself. */
    data class Link(
        val url: String,
        val includeTags: Boolean = false,
        val includeCategories: Boolean = false,
    ) : ImportSource

    /** A page's HTML or its recipe JSON, read on this device. [url] is where it came from, if known. */
    data class Page(
        val data: String,
        val url: String? = null,
        val includeTags: Boolean = false,
        val includeCategories: Boolean = false,
    ) : ImportSource

    /** Text, photos or documents that the group's AI provider reads. The first photo is the cover. */
    data class Ai(
        val text: String = "",
        val photos: List<ImportFile> = emptyList(),
        val documents: List<ImportFile> = emptyList(),
        /** The language to translate into, in English, or null to leave the recipe as it is. */
        val translateTo: String? = null,
        val createOrganizers: Boolean = false,
    ) : ImportSource

    /** A `.zip` exported from Mealie. */
    data class Archive(val file: ImportFile) : ImportSource

    /** A list the server works through on its own. The organizers go on every recipe. */
    data class Several(
        val links: List<String>,
        val tags: List<Organizer> = emptyList(),
        val categories: List<Organizer> = emptyList(),
    ) : ImportSource
}

/** Something dragged onto the window. It only fills in a form: nothing is sent until the person says so. */
sealed interface ImportDrop {
    data class Link(val url: String) : ImportDrop
    data class Photos(val files: List<ImportFile>) : ImportDrop
    data class Document(val file: ImportFile) : ImportDrop
}

/** The form that takes it. */
val ImportDrop.way: ImportWay
    get() = when (this) {
        is ImportDrop.Link -> ImportWay.Link
        is ImportDrop.Photos -> ImportWay.Photos
        is ImportDrop.Document -> ImportWay.File
    }

/** One import, from the moment it is asked for until its result is dismissed. */
data class ImportJob(
    val id: String,
    val source: ImportSource,
    val startedAt: Instant,
    val phase: ImportPhase,
)

sealed interface ImportPhase {
    /** Saved while the server was out of reach; sent once it answers. */
    data object Waiting : ImportPhase

    /**
     * [message] is the server's own progress text, in the device's language where it has it, and
     * [finished] the ones before it.
     */
    data class Running(val message: String? = null, val finished: List<String> = emptyList()) : ImportPhase

    /** The connection dropped after the import was sent. The server carries on; its recipe is looked for. */
    data object Reconnecting : ImportPhase

    data class Done(val recipe: ImportedRecipe) : ImportPhase

    /** [ImportSource.Several] is over; some links may have failed. */
    data class Finished(val report: ImportReport) : ImportPhase

    data class Failed(val error: ImportError) : ImportPhase
}

data class ImportedRecipe(val id: String, val name: String, val image: String)

/** A recipe already saved from the same address. */
data class ExistingRecipe(val id: String, val name: String, val image: String, val addedAt: Instant)

data class ImportReport(
    val id: String,
    val startedAt: Instant?,
    val inProgress: Boolean,
    val results: List<ImportResult>,
) {
    val imported: List<ImportResult> get() = results.filter { it.success }
    val failed: List<ImportResult> get() = results.filterNot { it.success }
}

data class ImportResult(
    val success: Boolean,
    /** The recipe's name when it was imported. */
    val name: String?,
    /** The link when it wasn't. */
    val url: String?,
    /** What the server said, for results in a form this app doesn't know. */
    val message: String,
    /** Null when the recipe couldn't be found again, so it can't be opened from here. */
    val recipe: ImportedRecipe?,
)

sealed interface ImportError {
    /** The server didn't answer, so nothing was sent. */
    data object Unreachable : ImportError

    /** The server looked and found no recipe. */
    data object NoRecipe : ImportError

    /** The server couldn't open the site. */
    data object SiteUnreachable : ImportError

    data object TooLarge : ImportError

    data object NotAllowed : ImportError

    /** This Mealie version has no such import. */
    data object Unsupported : ImportError

    /** The connection dropped and no recipe turned up afterwards. */
    data object Lost : ImportError

    /** Anything else, with the server's text when it gave one. */
    data class Rejected(val message: String?) : ImportError
}

/** The switches on the import screens, remembered between imports. */
data class ImportOptions(
    val includeTags: Boolean = false,
    val includeCategories: Boolean = false,
    val translate: Boolean = false,
    val createOrganizers: Boolean = false,
)
