package dev.juanrincon.opensimmer.recipes.imports.presentation.orbit

import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportOptions
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe

/** What another app shared: its [text], with a link somewhere in it, and the page's [title] if it sent one. */
data class ShareImportArgs(val text: String?, val title: String? = null)

data class ShareImportState(
    /** Null when there was no link in what was shared. */
    val url: String? = null,
    val title: String? = null,
    /** Null until the session has been read. */
    val signedIn: Boolean? = null,
    /** Whose recipes it's added to, once known. */
    val owner: String? = null,
    /** The server's address without its scheme. */
    val server: String? = null,
    val options: ImportOptions = ImportOptions(),
    /** A recipe already saved from this link. */
    val existing: ExistingRecipe? = null,
    val step: ShareImportStep = ShareImportStep.Confirm,
) {
    /** One switch here for what the link form splits in two. */
    val bringsOrganizers: Boolean get() = options.includeTags || options.includeCategories
}

sealed interface ShareImportStep {
    data object Confirm : ShareImportStep
    data class Importing(val phase: ImportPhase) : ShareImportStep
    data class Done(val recipe: ImportedRecipe) : ShareImportStep
    data object SavedForLater : ShareImportStep

    /** [jobId] opens it in the app, which has other ways of getting the recipe. */
    data class Failed(val jobId: String, val error: ImportError) : ShareImportStep
}

sealed interface ShareImportIntent {
    data object OrganizersToggled : ShareImportIntent
    data object ImportClicked : ShareImportIntent
}
