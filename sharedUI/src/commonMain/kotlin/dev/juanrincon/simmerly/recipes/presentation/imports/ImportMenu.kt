package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.plainText
import dev.juanrincon.simmerly.recipes.imports.domain.ImportLinks
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportArgs
import kotlinx.coroutines.launch

/** The first link in what was copied last, or null. */
internal suspend fun Clipboard.copiedLink(): String? = getClipEntry()?.plainText()?.let(ImportLinks::first)

/** Import beside the title on wide windows, with the phone sheet's ways in as a menu. */
@Composable
internal fun ImportMenuButton(imports: RecipeImports, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(
            onClick = { open = true },
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
            Text("Import")
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.width(376.dp),
        ) {
            val pick: (ImportWay, String?) -> Unit = { way, url ->
                open = false
                imports.onOpen(RecipeImportArgs(way, url))
            }
            PasteRow(onLink = { pick(ImportWay.Link, it) })
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            ImportWayRows(imports.state.ai, onPick = { pick(it, null) })
            val bannerPadding = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)
            when {
                imports.state.ai.needsSetUp -> SetUpAiBanner(
                    imports.state.ai,
                    onSetUpAi = {
                        open = false
                        imports.onSetUpAi()
                    },
                    bannerPadding,
                )
                DESKTOP_IMPORT -> ImportBanner(
                    icon = Icons.Outlined.Download,
                    text = "You can also drop a link, photos or a file anywhere on this window.",
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = bannerPadding,
                )
                else -> ShareTip(bannerPadding)
            }
        }
    }
}

@Composable
private fun PasteRow(onLink: (String) -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf<String?>(null) }
    var looked by remember { mutableStateOf(false) }
    // Android tells people when an app reads what they copied, so there it waits for the tap.
    if (DESKTOP_IMPORT) LaunchedEffect(Unit) {
        copied = clipboard.copiedLink()
        looked = true
    }
    WayRow(
        icon = Icons.Outlined.ContentPaste,
        title = "Paste copied link",
        sub = when {
            copied != null -> copied?.let(ImportLinks::display).orEmpty()
            looked -> "There’s no link in what you copied last"
            else -> "Uses the link you copied last"
        },
        trailing = if (DESKTOP_IMPORT) {
            {
                Text(
                    "$SHORTCUT_KEY V",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else null,
    ) {
        scope.launch {
            val link = clipboard.copiedLink()
            looked = true
            copied = link
            if (link != null) onLink(link)
        }
    }
}
