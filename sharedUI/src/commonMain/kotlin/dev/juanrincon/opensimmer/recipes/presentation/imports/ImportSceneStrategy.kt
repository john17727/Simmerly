package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import dev.juanrincon.opensimmer.core.presentation.navigation.isRecipeLibraryWidth

/**
 * Keeps what was on screen under an import on wide windows; on a phone the import is an ordinary
 * full screen. Unlike `SheetOrDialogSceneStrategy` it draws no dialog of its own: the import screen
 * does, because one of its steps (the page browser) fills the pane instead.
 */
class ImportSceneStrategy<T : Any>(private val over: Boolean) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val entry = entries.lastOrNull() ?: return null
        if (!over || entry.metadata[ImportKey] != true) return null
        return ImportScene(entry, entries.dropLast(1))
    }

    private data class ImportScene<T : Any>(
        private val entry: NavEntry<T>,
        override val previousEntries: List<NavEntry<T>>,
    ) : OverlayScene<T> {
        override val key: Any = entry.contentKey
        override val entries: List<NavEntry<T>> = listOf(entry)
        override val overlaidEntries: List<NavEntry<T>> = previousEntries
        override val content: @Composable () -> Unit = {
            Box(Modifier.fillMaxSize()) { entry.Content() }
        }
    }

    companion object {
        private object ImportKey : NavMetadataKey<Boolean>

        /** Marks an entry to stay over the ones beneath it on wide windows. */
        fun import(): Map<String, Any> = metadata { put(ImportKey, true) }
    }
}

@Composable
fun <T : Any> rememberImportSceneStrategy(): ImportSceneStrategy<T> {
    val over = isRecipeLibraryWidth()
    return remember(over) { ImportSceneStrategy(over) }
}
