package dev.juanrincon.simmerly.profile.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import dev.juanrincon.simmerly.core.presentation.navigation.isProfileTwoPane
import dev.juanrincon.simmerly.profile.presentation.ProfileTwoPaneLayout

/**
 * Profile's master-detail layout as a Navigation 3 scene, after the official two-pane recipe.
 *
 * From [isProfileTwoPane] width up, the entry marked [listPane] (the section list) is drawn beside
 * the topmost entry marked [detailPane] (a section or an open setting), or beside the list's
 * placeholder when nothing is open. Narrower windows get no scene, so each entry fills the window.
 *
 * The scene only looks at entries from the list entry on, so it still works once the start tab's
 * entries sit underneath Profile's in a shared back stack.
 */
class ProfileTwoPaneSceneStrategy<T : Any>(private val twoPane: Boolean) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        if (!twoPane) return null
        val last = entries.lastOrNull() ?: return null
        val role = last.metadata[PaneKey] ?: return null
        val listIndex = entries.indexOfLast { it.metadata[PaneKey] is Pane.List }
        if (listIndex < 0) return null
        val list = entries[listIndex]
        val detail = last.takeIf { role is Pane.Detail }
        return ProfileTwoPaneScene(
            list = list,
            detail = detail,
            placeholder = (list.metadata[PaneKey] as Pane.List).detailPlaceholder,
            // One entry is pushed at a time, so back removes just the top one, as in the recipe.
            previousEntries = entries.dropLast(1),
        )
    }

    /** Equality leaves out [placeholder], a lambda that's rebuilt on every recomposition. */
    private class ProfileTwoPaneScene<T : Any>(
        private val list: NavEntry<T>,
        private val detail: NavEntry<T>?,
        private val placeholder: @Composable () -> Unit,
        override val previousEntries: List<NavEntry<T>>,
    ) : Scene<T> {
        // Keyed by the list alone, so opening a section or setting swaps the detail pane in place
        // instead of animating the whole layout as a new scene.
        override val key: Any = list.contentKey
        override val entries: List<NavEntry<T>> = listOfNotNull(list, detail)

        override val content: @Composable () -> Unit = {
            ProfileTwoPaneLayout(
                listPane = { list.Content() },
                detailPane = { detail?.Content() ?: placeholder() },
            )
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ProfileTwoPaneScene<*>) return false
            return list == other.list && detail == other.detail && previousEntries == other.previousEntries
        }

        override fun hashCode(): Int {
            var result = list.hashCode()
            result = 31 * result + (detail?.hashCode() ?: 0)
            result = 31 * result + previousEntries.hashCode()
            return result
        }
    }

    private sealed interface Pane {
        class List(val detailPlaceholder: @Composable () -> Unit) : Pane
        data object Detail : Pane
    }

    companion object {
        private object PaneKey : NavMetadataKey<Pane>

        /** Marks the section list; [detailPlaceholder] fills the detail pane while nothing is open. */
        fun listPane(detailPlaceholder: @Composable () -> Unit): Map<String, Any> =
            metadata { put(PaneKey, Pane.List(detailPlaceholder)) }

        /** Marks a section or setting shown beside the list. */
        fun detailPane(): Map<String, Any> = metadata { put(PaneKey, Pane.Detail) }
    }
}

/** A [ProfileTwoPaneSceneStrategy] that switches with the window width. */
@Composable
fun <T : Any> rememberProfileTwoPaneSceneStrategy(): ProfileTwoPaneSceneStrategy<T> {
    val twoPane = isProfileTwoPane()
    return remember(twoPane) { ProfileTwoPaneSceneStrategy(twoPane) }
}
