package dev.juanrincon.opensimmer.recipes.presentation.imports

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
import dev.juanrincon.opensimmer.core.presentation.plainText
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.import_import
import opensimmer.shared.generated.resources.import_paste_copied_link
import opensimmer.shared.generated.resources.import_theres_no_link_in_what_you
import opensimmer.shared.generated.resources.import_uses_the_link_you_copied_last
import opensimmer.shared.generated.resources.import_you_can_also_drop_a_link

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
            Text(stringResource(Res.string.import_import))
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
                    text = stringResource(Res.string.import_you_can_also_drop_a_link),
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
        title = stringResource(Res.string.import_paste_copied_link),
        sub = when {
            copied != null -> copied?.let(ImportLinks::display).orEmpty()
            looked -> stringResource(Res.string.import_theres_no_link_in_what_you)
            else -> stringResource(Res.string.import_uses_the_link_you_copied_last)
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
