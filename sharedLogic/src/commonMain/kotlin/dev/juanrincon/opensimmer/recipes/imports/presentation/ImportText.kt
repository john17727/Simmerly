package dev.juanrincon.opensimmer.recipes.imports.presentation

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay

/** Wording that Compose and SwiftUI share. */
object ImportText {
    /** What went wrong, for the ways in that show it above their form. */
    fun error(error: ImportError, way: ImportWay): UiText = when (error) {
        ImportError.NoRecipe -> when (way) {
            ImportWay.Photos -> uiText(StringKey.ImportNoRecipeInPhotos)
            ImportWay.Text -> uiText(StringKey.ImportNoRecipeInText)
            ImportWay.File -> uiText(StringKey.ImportNoRecipeInFile)
            ImportWay.Link, ImportWay.Several -> uiText(StringKey.ImportNoRecipeThere)
        }
        ImportError.SiteUnreachable -> uiText(StringKey.ImportSiteUnreachable)
        ImportError.TooLarge ->
            if (way == ImportWay.Photos) uiText(StringKey.ImportPhotosTooLarge)
            else uiText(StringKey.ImportTooLarge)
        ImportError.NotAllowed -> uiText(StringKey.ImportNotAllowed)
        ImportError.Unsupported -> uiText(StringKey.ImportUnsupported)
        ImportError.Lost -> uiText(StringKey.ImportLost)
        ImportError.Unreachable -> uiText(StringKey.ImportServerUnreachable)
        is ImportError.Rejected -> error.message?.let { uiText(StringKey.ImportServerSaid, it) } ?: uiText(StringKey.ImportFailed)
    }

    /** What is going on right now, in the server's own words when it has said something. */
    fun progress(phase: ImportPhase): UiText = when (phase) {
        is ImportPhase.Running -> phase.message?.asUiText() ?: uiText(StringKey.ImportSending)
        ImportPhase.Reconnecting -> uiText(StringKey.ImportReconnecting)
        else -> uiText(StringKey.ImportFinishing)
    }
}
