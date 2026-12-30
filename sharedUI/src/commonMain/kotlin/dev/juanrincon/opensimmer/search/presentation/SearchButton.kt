package dev.juanrincon.opensimmer.search.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.recipes_search

/** Opens search over whatever tab is showing. Set by the app shell; does nothing in previews. */
val LocalOpenSearch = staticCompositionLocalOf<() -> Unit> { {} }

/** The search icon at the top of every tab. */
@Composable
fun SearchButton(modifier: Modifier = Modifier) {
    IconButton(onClick = LocalOpenSearch.current, modifier = modifier) {
        Icon(Icons.Rounded.Search, contentDescription = stringResource(Res.string.recipes_search))
    }
}
