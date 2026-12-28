package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import dev.juanrincon.opensimmer.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth

/**
 * Which of the three designs the editor follows. The foldable layout starts where Recipes shows
 * its library beside the list (Expanded, 840dp), so the two screens change together; the desktop
 * one where the app goes two-pane.
 */
internal enum class EditLayout {
    Phone, Fold, Desk;

    /** Sheets become dialogs and menus, and ingredients sit beside the steps. */
    val wide: Boolean get() = this != Phone
}

@Composable
internal fun rememberEditLayout(): EditLayout = when {
    isTwoPaneWidth() -> EditLayout.Desk
    isRecipeLibraryWidth() -> EditLayout.Fold
    else -> EditLayout.Phone
}

/** The layout in effect, for the pieces shared between layouts (photo, sheets). */
internal val LocalEditLayout = staticCompositionLocalOf { EditLayout.Phone }

/** Whether a picture can be dropped on the photo: true on desktop, where files come from a file manager. */
internal expect val PHOTO_DROP_SUPPORTED: Boolean

/**
 * Takes a picture dropped from the file manager (desktop only; elsewhere it does nothing).
 * [onDrop] gets the file's bytes and its extension.
 */
internal expect fun Modifier.photoDropTarget(onDrop: (bytes: ByteArray, extension: String) -> Unit): Modifier
