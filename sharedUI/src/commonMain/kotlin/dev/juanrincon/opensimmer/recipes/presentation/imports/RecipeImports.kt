package dev.juanrincon.opensimmer.recipes.presentation.imports

import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubState
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs

/** What the recipe list needs to offer imports and show the ones under way. */
class RecipeImports(
    val state: ImportHubState,
    val onEvent: (ImportHubIntent) -> Unit,
    val onOpen: (RecipeImportArgs) -> Unit,
    val onOpenReport: (reportId: String) -> Unit,
    /** A recipe that finished importing out of sight. */
    val onOpenImported: (recipeId: String) -> Unit,
    val onSetUpAi: () -> Unit,
)
