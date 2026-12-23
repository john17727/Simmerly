package dev.juanrincon.simmerly.recipes.imports.presentation

import dev.juanrincon.simmerly.recipes.imports.domain.ImportError
import dev.juanrincon.simmerly.recipes.imports.domain.ImportPhase
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay

/** Wording that Compose and SwiftUI share. */
object ImportText {
    /** What went wrong, for the ways in that show it above their form. */
    fun error(error: ImportError, way: ImportWay): String = when (error) {
        ImportError.NoRecipe -> when (way) {
            ImportWay.Photos ->
                "Your server couldn’t find a recipe in these photos. Try again with the whole page in view, in good light."
            ImportWay.Text -> "Your server couldn’t find a recipe in this text. Check that the ingredients and steps are in it."
            ImportWay.File -> "Your server couldn’t find a recipe in this file."
            ImportWay.Link, ImportWay.Several -> "Your server couldn’t find a recipe there."
        }
        ImportError.SiteUnreachable -> "Your server couldn’t open the site."
        ImportError.TooLarge ->
            if (way == ImportWay.Photos) "These photos are too big for your server. Try fewer of them."
            else "That’s too big for your server."
        ImportError.NotAllowed -> "Your account isn’t allowed to add recipes on this server."
        ImportError.Unsupported -> "Your server’s version of Mealie can’t import this way. Updating it should help."
        ImportError.Lost ->
            "The connection to your server dropped and no recipe has turned up since. Check your recipes before trying again."
        ImportError.Unreachable -> "Simmerly can’t reach your server right now."
        is ImportError.Rejected -> error.message?.let { "Your server said: $it" } ?: "Your server couldn’t import this. Try again."
    }

    /** What is going on right now, in the server's own words when it has said something. */
    fun progress(phase: ImportPhase): String = when (phase) {
        is ImportPhase.Running -> phase.message ?: "Sending it to your server"
        ImportPhase.Reconnecting -> "The connection dropped. Looking for the recipe on your server"
        else -> "Finishing up"
    }
}
