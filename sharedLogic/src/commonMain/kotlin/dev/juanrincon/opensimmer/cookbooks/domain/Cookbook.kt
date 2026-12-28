package dev.juanrincon.opensimmer.cookbooks.domain

import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import kotlinx.coroutines.flow.Flow
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

data class Cookbook(
    val id: String,
    val slug: String,
    val name: String,
    // Swift export drops members named `description`, which clash with NSObject's.
    @OptIn(ExperimentalObjCName::class)
    @ObjCName(swiftName = "descriptionText")
    val description: String,
    val public: Boolean,
    val position: Int,
    val householdId: String,
    val householdName: String,
    /** In the signed-in user's household: only these can be edited, reordered or deleted. */
    val isMine: Boolean,
    /**
     * Its filter as the Filters sheet sees it, or null when it was built in Mealie with logic the
     * sheet can't express ("or" across filters): such a cookbook is read-only here.
     */
    val filters: RecipeFilters?,
    /** Recipe count, or null until its cover has loaded. */
    val total: Int?,
    /** Up to four photos for the cover mosaic. */
    val coverImages: List<String>,
    /** Saved from this device and not opened yet. */
    val isNew: Boolean,
) {
    val isAdvanced: Boolean get() = filters == null
}

sealed interface CookbookError {
    data object Network : CookbookError
    data object NotFound : CookbookError
    /** Only the user's own household's cookbooks can be changed. */
    data object NotEditable : CookbookError
}

interface CookbookRepository {
    fun observeCookbooks(): Flow<List<Cookbook>>

    fun observeCookbook(id: String): Flow<Cookbook?>

    /**
     * Syncs the list and covers; skips the network within the TTL unless [force]. Also tells the
     * server about deletes whose Undo is over but which never reached it.
     */
    suspend fun refresh(force: Boolean = false): Either<CookbookError, Unit>

    /** Save as cookbook: a new cookbook in the user's household, last on the shelf. */
    suspend fun create(
        name: String,
        description: String,
        filters: RecipeFilters,
        public: Boolean,
    ): Either<CookbookError, Cookbook>

    /** Edit details, and the filter too when [filters] isn't null. */
    suspend fun update(
        id: String,
        name: String,
        description: String,
        public: Boolean,
        filters: RecipeFilters? = null,
    ): Either<CookbookError, Unit>

    /** Hides it at once; [commitDelete] tells the server when the Undo snackbar ends. */
    suspend fun markDeleted(id: String)

    suspend fun undoDelete(id: String)

    /**
     * The Undo for [id] is over. Call it before [commitDelete]: if that never gets to run, because
     * its screen went away, the next [refresh] deletes the cookbook instead.
     */
    fun endUndo(id: String)

    /** Deletes it on the server; on failure it comes back. */
    suspend fun commitDelete(id: String): Either<CookbookError, Unit>

    /** New order for the user's household's cookbooks. */
    suspend fun reorder(orderedIds: List<String>): Either<CookbookError, Unit>

    /** Copies another household's cookbook into the user's own. */
    suspend fun copy(id: String): Either<CookbookError, Cookbook>

    /** Opened: drops the New tag. */
    suspend fun markSeen(id: String)

    /** Mealie's own cookbooks page, where filters OpenSimmer can't express are edited. */
    suspend fun mealieCookbooksUrl(): Either<CookbookError, String>
}
