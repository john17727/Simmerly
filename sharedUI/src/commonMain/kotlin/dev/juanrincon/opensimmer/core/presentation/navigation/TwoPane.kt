package dev.juanrincon.opensimmer.core.presentation.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * Window width from which the app lays screens out as side-by-side panes and uses the desktop
 * designs. This is deliberately above the Expanded size class (840dp): an unfolded foldable sits
 * just over 840dp, and once the navigation rail is taken off there isn't room for a list next to
 * a detail pane. Below this the app shows one pane at a time.
 */
const val TWO_PANE_MIN_WIDTH_DP = 1000

/** Whether the window is wide enough for the two-pane / desktop layouts. */
@Composable
fun isTwoPaneWidth(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isWidthAtLeastBreakpoint(TWO_PANE_MIN_WIDTH_DP)

/** Whether the window is at least Medium width (600dp), where the phone's single column stretches. */
@Composable
fun isMediumWidthOrWider(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/**
 * Whether Recipes shows its library beside the recipes (the foldable design). From Expanded
 * (840dp): below that, once the rail is taken off, there's no room for both, and the phone's
 * layout stretches instead.
 */
@Composable
fun isRecipeLibraryWidth(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

/**
 * Width of the desktop Recipes list pane, which holds the library column (272dp) and the recipe
 * list. The design's 440dp list fits from Extra-large windows; below that the list gives up 40dp
 * so the detail pane keeps room.
 */
@Composable
fun recipeLibraryPaneWidth(): Dp =
    if (currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND)) 712.dp
    else 672.dp

/** Window width from which Profile shows its section list beside the selected section. */
const val PROFILE_TWO_PANE_MIN_WIDTH_DP = 600

/**
 * Whether Profile uses its master-detail layout. Unlike the list-detail screens this starts at
 * Medium width, so an unfolded foldable gets the foldable design; the rail stays beside it.
 */
@Composable
fun isProfileTwoPane(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isWidthAtLeastBreakpoint(PROFILE_TWO_PANE_MIN_WIDTH_DP)

/**
 * The default [PaneScaffoldDirective] without a gutter between panes, held to a single pane until
 * [TWO_PANE_MIN_WIDTH_DP] so a list-detail scene and the screens inside it always switch layout at
 * the same width.
 *
 * [extraPaneOpen] lets an open extra pane (comments) sit beside the detail pane from the Expanded
 * width class (840dp) up, as the Material guidance has it, instead of replacing it: there the list
 * hides and the detail and extra panes share the window.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun rememberTwoPaneDirective(extraPaneOpen: Boolean = false): PaneScaffoldDirective {
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive = calculatePaneScaffoldDirective(windowAdaptiveInfo)
    val expanded = windowAdaptiveInfo.windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    // No gutter between panes: the detail pane and the comments sheet draw their own edge rules.
    return when {
        isTwoPaneWidth() -> directive.copy(horizontalPartitionSpacerSize = 0.dp)
        extraPaneOpen && expanded ->
            directive.copy(maxHorizontalPartitions = 2, horizontalPartitionSpacerSize = 0.dp)
        else -> directive.copy(maxHorizontalPartitions = 1, horizontalPartitionSpacerSize = 0.dp)
    }
}
