package dev.juanrincon.opensimmer.recipes.share.presentation

import kotlinx.datetime.LocalDate

sealed interface RecipeShareIntent {
    /** Share was opened from the recipe: start over and look for links. */
    data object Opened : RecipeShareIntent
    data object Closed : RecipeShareIntent
    data class TabSelected(val tab: ShareTab) : RecipeShareIntent

    data class SpanSelected(val span: ShareSpan) : RecipeShareIntent
    data class DatePicked(val date: LocalDate) : RecipeShareIntent
    data object CreateLink : RecipeShareIntent

    /** "All links" or "New link", whichever applies. */
    data object MoreClicked : RecipeShareIntent
    data object NewLinkClicked : RecipeShareIntent
    data class LinkOpened(val id: String) : RecipeShareIntent
    data object ListLinkCopied : RecipeShareIntent

    data class TurnOffRequested(val id: String) : RecipeShareIntent
    data object TurnOffDismissed : RecipeShareIntent
    data object TurnOffConfirmed : RecipeShareIntent

    data object ToggleIngredients : RecipeShareIntent
    data object ToggleSteps : RecipeShareIntent
    data object ToggleOriginalLink : RecipeShareIntent
}
