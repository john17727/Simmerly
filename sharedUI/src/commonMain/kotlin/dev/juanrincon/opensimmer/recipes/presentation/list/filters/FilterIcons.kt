package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys

internal fun groupIcon(group: OrganizerGroup): ImageVector = when (group) {
    OrganizerGroup.Categories -> Icons.Rounded.Category
    OrganizerGroup.Foods -> Icons.Rounded.Egg
    OrganizerGroup.Tags -> Icons.Rounded.Sell
    OrganizerGroup.Tools -> Icons.Rounded.Kitchen
}

internal fun shortcutIcon(key: String): ImageVector = when (key) {
    ShortcutKeys.FAVORITES -> Icons.Rounded.Favorite
    ShortcutKeys.QUICK -> Icons.Rounded.Timer
    ShortcutKeys.NOT_LATELY -> Icons.Rounded.SoupKitchen
    ShortcutKeys.TOP_RATED -> Icons.Rounded.Star
    else -> ShortcutKeys.parseOrganizer(key)?.first?.let(::groupIcon) ?: Icons.Rounded.Bolt
}

internal fun sortIcon(key: RecipeSortKey): ImageVector = when (key) {
    RecipeSortKey.DateAdded -> Icons.Rounded.History
    RecipeSortKey.Name -> Icons.Rounded.SortByAlpha
    RecipeSortKey.Rating -> Icons.Rounded.Star
    RecipeSortKey.TotalTime -> Icons.Rounded.Timer
    RecipeSortKey.LastMade -> Icons.Rounded.SoupKitchen
    RecipeSortKey.LastEdited -> Icons.Rounded.EditNote
    RecipeSortKey.Random -> Icons.Rounded.Casino
}

internal fun atomIcon(atom: FilterAtom): ImageVector = when (atom) {
    FilterAtom.Favorites -> Icons.Rounded.Favorite
    is FilterAtom.Time -> Icons.Rounded.Timer
    is FilterAtom.Rating -> Icons.Rounded.Star
    is FilterAtom.Made -> Icons.Rounded.SoupKitchen
    is FilterAtom.Organizer -> groupIcon(atom.group)
    is FilterAtom.MatchAll -> Icons.AutoMirrored.Rounded.MergeType
    is FilterAtom.AddedBy -> Icons.Rounded.Person
}
