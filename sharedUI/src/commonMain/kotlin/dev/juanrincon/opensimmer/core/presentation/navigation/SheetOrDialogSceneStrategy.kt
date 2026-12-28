@file:OptIn(ExperimentalMaterial3Api::class)

package dev.juanrincon.opensimmer.core.presentation.navigation

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/**
 * Shows an entry marked [sheetOrDialog] as a modal bottom sheet on a phone and as a centred
 * dialog from Medium width up, where a sheet would stretch across the window. Like
 * [BottomSheetSceneStrategy] it is an overlay strategy, so it must come before any non-overlay one
 * in `sceneStrategies`.
 *
 * The entry stays a normal back-stack entry, with its own ViewModel store and predictive back;
 * only its presentation changes. Unlike [BottomSheetSceneStrategy]'s full-height sheet, this one
 * keeps the drag handle and swipe-to-dismiss, for short forms such as "Add to shopping list".
 */
class SheetOrDialogSceneStrategy<T : Any>(private val dialog: Boolean) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val entry = entries.lastOrNull() ?: return null
        val style = entry.metadata[SheetOrDialogKey] ?: return null
        return SheetOrDialogScene(entry, entries.dropLast(1), style, dialog, onBack)
    }

    /** Equality, as in nav3's own `DialogScene`, leaves out [onBack] and the sheet state. */
    private class SheetOrDialogScene<T : Any>(
        private val entry: NavEntry<T>,
        override val previousEntries: List<NavEntry<T>>,
        private val style: Style,
        private val dialog: Boolean,
        private val onBack: () -> Unit,
    ) : OverlayScene<T> {
        override val key: Any = entry.contentKey
        override val entries: List<NavEntry<T>> = listOf(entry)
        override val overlaidEntries: List<NavEntry<T>> = previousEntries

        private var sheetState: SheetState? = null

        override val content: @Composable () -> Unit = {
            if (dialog) {
                Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(style.dialogWidth).heightIn(max = style.dialogMaxHeight)
                            .padding(vertical = 16.dp),
                    ) {
                        entry.Content()
                    }
                }
            } else {
                val state = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                )
                sheetState = state
                ModalBottomSheet(onDismissRequest = onBack, sheetState = state) {
                    entry.Content()
                }
            }
        }

        override suspend fun onRemove() {
            sheetState?.hide()
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is SheetOrDialogScene<*>) return false
            return key == other.key && entry == other.entry && previousEntries == other.previousEntries &&
                style == other.style && dialog == other.dialog
        }

        override fun hashCode(): Int {
            var result = key.hashCode()
            result = 31 * result + entry.hashCode()
            result = 31 * result + previousEntries.hashCode()
            result = 31 * result + style.hashCode()
            result = 31 * result + dialog.hashCode()
            return result
        }
    }

    private data class Style(val dialogWidth: Dp, val dialogMaxHeight: Dp)

    companion object {
        private object SheetOrDialogKey : NavMetadataKey<Style>

        /** Marks an entry to show as a sheet on a phone, or a [dialogWidth]-wide dialog on wider windows. */
        fun sheetOrDialog(dialogWidth: Dp = 720.dp, dialogMaxHeight: Dp = 760.dp): Map<String, Any> =
            metadata { put(SheetOrDialogKey, Style(dialogWidth, dialogMaxHeight)) }
    }
}

/** A [SheetOrDialogSceneStrategy] that switches between sheet and dialog with the window width. */
@Composable
fun <T : Any> rememberSheetOrDialogSceneStrategy(): SheetOrDialogSceneStrategy<T> {
    val dialog = isMediumWidthOrWider()
    return remember(dialog) { SheetOrDialogSceneStrategy(dialog) }
}
