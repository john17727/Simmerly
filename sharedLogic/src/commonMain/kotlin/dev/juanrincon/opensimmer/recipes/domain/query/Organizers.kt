package dev.juanrincon.opensimmer.recipes.domain.query

import arrow.core.Either
import kotlinx.coroutines.flow.Flow

/** A category, tag, tool or ingredient a filter can pick. */
data class Organizer(val id: String, val name: String)

/** The choices for the Filters sheet's pickers. */
interface OrganizerRepository {
    fun observeCategories(): Flow<List<Organizer>>
    fun observeTags(): Flow<List<Organizer>>
    fun observeTools(): Flow<List<Organizer>>

    /** Ingredients come from the server only: there are too many to keep on the device. */
    suspend fun searchFoods(query: String): Either<Unit, List<Organizer>>
}
