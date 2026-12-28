package dev.juanrincon.opensimmer.core.data

import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataEntity
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Identifies a cached dataset in `cache_metadata`. */
internal object CacheKeys {
    const val RECIPE_LIST = "recipe_list"
    const val REFERENCE_TAGS = "reference_data:tags"
    const val REFERENCE_CATEGORIES = "reference_data:categories"
    const val REFERENCE_TOOLS = "reference_data:tools"
    const val REFERENCE_UNITS = "reference_data:units"
    const val SHOPPING_LISTS = "shopping_lists"
    const val PROFILE = "profile"
    const val HOUSEHOLD = "household"
    const val HOUSEHOLD_MEMBERS = "household_members"
    const val GROUP = "group"
    const val OFFLINE_SYNC = "offline_sync"
    const val COOKBOOKS = "cookbooks"
    fun recipeDetail(id: String) = "recipe_detail:$id"
    fun recipeTimeline(id: String) = "recipe_timeline:$id"
    fun mealPlan(start: String, end: String) = "meal_plan:$start:$end"
    fun recipeQuery(key: String) = "recipe_query:$key"
}

/** How long a synced dataset counts as fresh. Tuned here, in one place. */
internal object CacheTtl {
    val RECIPE_LIST = 15.minutes
    val REFERENCE_DATA = 24.hours
    val RECIPE_DETAIL = 5.minutes
    val SHOPPING_LISTS = 1.minutes
    val RECIPE_TIMELINE = 5.minutes
    val MEAL_PLAN = 2.minutes
    val RECIPE_QUERY = 15.minutes
    val COOKBOOKS = 2.minutes
}

/**
 * The single freshness policy: a dataset is stale when it was never synced or its last sync is
 * older than its TTL. Pull-to-refresh and other explicit refreshes skip [isStale] and go straight
 * to the network, then call [markSynced].
 */
internal class Freshness(
    private val dao: CacheMetadataDao,
    private val clock: Clock = Clock.System,
) {
    suspend fun isStale(key: String, ttl: Duration): Boolean {
        val syncedAt = dao.get(key)?.lastSyncedAt ?: return true
        // A clock moved backwards leaves a "future" sync time; treat that as stale, not fresh.
        val age = clock.now() - syncedAt
        return age < Duration.ZERO || age >= ttl
    }

    suspend fun markSynced(key: String) {
        dao.upsert(CacheMetadataEntity(key, clock.now()))
    }

    suspend fun invalidate(key: String) {
        dao.delete(key)
    }
}
