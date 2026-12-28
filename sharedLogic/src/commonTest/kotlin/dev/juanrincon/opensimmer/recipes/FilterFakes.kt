package dev.juanrincon.opensimmer.recipes

import androidx.paging.PagingData
import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookRepository
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.HouseholdMembers
import dev.juanrincon.opensimmer.profile.domain.MembersRepository
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.recipes.domain.query.MatchCount
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerRepository
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQueryRepository
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQueryStatus
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutSettings
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeRecipeQueryRepository : RecipeQueryRepository {
    /** Answers [matchCount]; the default counts nothing as 10 and anything filtered as 3. */
    var count: (RecipeQuery) -> Int = { if (it.filters.isEmpty) 10 else 3 }
    var onDevice = false
    val requested = mutableListOf<RecipeQuery>()

    override fun filteredRecipes(query: RecipeQuery): Flow<PagingData<RecipeSummary>> {
        requested += query
        return flowOf(PagingData.empty())
    }

    override fun observeStatus(query: RecipeQuery): Flow<RecipeQueryStatus> =
        flowOf(RecipeQueryStatus(count(query), fromServer = !onDevice))

    override suspend fun matchCount(query: RecipeQuery): MatchCount = MatchCount(count(query), onDevice)
}

class FakeOrganizerRepository : OrganizerRepository {
    val categories = MutableStateFlow(listOf(Organizer("c1", "Dinner"), Organizer("c2", "Breakfast")))
    val tags = MutableStateFlow(listOf(Organizer("t1", "Weeknight")))
    val tools = MutableStateFlow(listOf(Organizer("w1", "Wok")))
    var foods: Either<Unit, List<Organizer>> = listOf(Organizer("f1", "Chicken")).right()
    val searches = mutableListOf<String>()

    override fun observeCategories(): Flow<List<Organizer>> = categories
    override fun observeTags(): Flow<List<Organizer>> = tags
    override fun observeTools(): Flow<List<Organizer>> = tools
    override suspend fun searchFoods(query: String): Either<Unit, List<Organizer>> {
        searches += query
        return foods
    }
}

class FakeShortcutsRepository : RecipeShortcutsRepository {
    val settings = MutableStateFlow(RecipeShortcutSettings())
    override fun observe(): Flow<RecipeShortcutSettings> = settings
    override suspend fun update(transform: (RecipeShortcutSettings) -> RecipeShortcutSettings) {
        settings.value = transform(settings.value)
    }
}

class FakeCookbookRepository : CookbookRepository {
    var createResult: Either<CookbookError, Unit> = Unit.right()
    val created = mutableListOf<Pair<String, RecipeFilters>>()
    val cookbooks = MutableStateFlow(emptyList<Cookbook>())
    var updateResult: Either<CookbookError, Unit> = Unit.right()
    val updates = mutableListOf<Update>()
    var reorderResult: Either<CookbookError, Unit> = Unit.right()
    val reorders = mutableListOf<List<String>>()
    var commitResult: Either<CookbookError, Unit> = Unit.right()
    val events = mutableListOf<String>()
    var copyResult: Either<CookbookError, Cookbook> = CookbookError.NotFound.left()
    var urlResult: Either<CookbookError, String> = "https://mealie.test/g/home/cookbooks".right()
    var refreshes = 0

    data class Update(val id: String, val name: String, val description: String, val public: Boolean, val filters: RecipeFilters?)

    override fun observeCookbooks(): Flow<List<Cookbook>> = cookbooks
    override fun observeCookbook(id: String): Flow<Cookbook?> = cookbooks.map { list -> list.firstOrNull { it.id == id } }
    override suspend fun refresh(force: Boolean): Either<CookbookError, Unit> {
        refreshes++
        return Unit.right()
    }
    override suspend fun create(
        name: String,
        description: String,
        filters: RecipeFilters,
        public: Boolean,
    ): Either<CookbookError, Cookbook> = createResult.map {
        created += name to filters
        aCookbook(id = "new-${created.size}", name = name, filters = filters)
    }
    override suspend fun update(
        id: String,
        name: String,
        description: String,
        public: Boolean,
        filters: RecipeFilters?,
    ): Either<CookbookError, Unit> = updateResult.onRight { updates += Update(id, name, description, public, filters) }
    override suspend fun markDeleted(id: String) {
        events += "markDeleted:$id"
    }
    override suspend fun undoDelete(id: String) {
        events += "undo:$id"
    }
    override fun endUndo(id: String) {
        events += "endUndo:$id"
    }
    override suspend fun commitDelete(id: String): Either<CookbookError, Unit> = commitResult.also { events += "commit:$id" }
    override suspend fun reorder(orderedIds: List<String>): Either<CookbookError, Unit> =
        reorderResult.also { reorders += orderedIds }
    override suspend fun copy(id: String): Either<CookbookError, Cookbook> = copyResult
    override suspend fun markSeen(id: String) {
        events += "seen:$id"
    }
    override suspend fun mealieCookbooksUrl(): Either<CookbookError, String> = urlResult
}

fun aCookbook(
    id: String = "cb1",
    name: String = "Quick dinners",
    filters: RecipeFilters? = RecipeFilters(),
    isMine: Boolean = true,
    position: Int = 1,
    public: Boolean = false,
) = Cookbook(
    id = id, slug = id, name = name, description = "", public = public, position = position,
    householdId = "h1", householdName = "Home", isMine = isMine, filters = filters,
    total = null, coverImages = emptyList(), isNew = true,
)

/** A household with nobody to list; refreshing it always works. */
class EmptyMembersRepository : MembersRepository {
    override fun observe(): Flow<HouseholdMembers> = flowOf(HouseholdMembers(emptyList(), null))
    override suspend fun refresh(detailed: Boolean): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
    override suspend fun setPermissions(memberId: String, permissions: UserPermissions) =
        Unit.right()
    override suspend fun households(): Either<DataError.NetworkError<Unit>, List<Household>> = emptyList<Household>().right()
    override suspend fun move(memberId: String, household: Household): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
    override suspend fun delete(memberId: String): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
}
