@file:Suppress("unused") // Used from Swift

package dev.juanrincon.simmerly

import dev.juanrincon.simmerly.profile.domain.AiSettings
import dev.juanrincon.simmerly.profile.presentation.orbit.EditProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSectionUi
import dev.juanrincon.simmerly.profile.presentation.orbit.ProviderEditor
import dev.juanrincon.simmerly.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.simmerly.server.presentation.orbit.RestoreFlow
import dev.juanrincon.simmerly.timeline.presentation.orbit.TimelineState

/*
 * Swift export (Kotlin 2.5.0, Beta) can't bridge collections of Kotlin enums: reading one crashes
 * on a failed cast in the generated getter. These give Swift the ordinals instead, and the Swift
 * side rebuilds the enums with `init(rawValue:)` (see Core/Kotlin/KotlinEnumBridging.swift).
 * Being in the root package, they arrive as Swift extensions on the state types.
 *
 * Delete this file when Swift export bridges enum collections itself.
 */

val ProfileSectionUi.rowOrdinals: List<Int> get() = rows.map { it.ordinal }

val EditProfileState.permissionOrdinals: List<Int> get() = permissions.map { it.ordinal }

val RecipeDetailsState.mobileTabOrdinals: List<Int> get() = mobileTabs.map { it.ordinal }

val TimelineState.visibleTypeOrdinals: List<Int> get() = visibleTypes.map { it.ordinal }

val ProviderEditor.errorOrdinals: List<Int> get() = errors.map { it.ordinal }

fun AiSettings.roleOrdinalsOf(id: String): List<Int> = rolesOf(id).map { it.ordinal }

val RestoreFlow.Running.stepOrdinals: List<Int> get() = steps.map { it.ordinal }
