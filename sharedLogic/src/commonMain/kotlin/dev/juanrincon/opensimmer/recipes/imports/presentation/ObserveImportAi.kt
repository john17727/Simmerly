package dev.juanrincon.opensimmer.recipes.imports.presentation

import dev.juanrincon.opensimmer.profile.domain.GroupRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportAi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the group's AI settings, as cached, let this user import from. */
internal fun observeImportAi(group: GroupRepository, profile: ProfileRepository): Flow<ImportAi> =
    combine(group.observe(), profile.observeUser()) { details, user ->
        val ai = details?.ai
        fun name(id: String?) = ai?.providers?.firstOrNull { it.id == id }?.name
        ImportAi(
            loaded = details != null,
            enabled = ai?.enabled == true,
            canReadPhotos = ai?.enabled == true && ai.photos != null,
            provider = name(ai?.main),
            photoProvider = name(ai?.photos),
            canSetUp = ai != null && user?.permissions?.canManage == true,
        )
    }.distinctUntilChanged()
