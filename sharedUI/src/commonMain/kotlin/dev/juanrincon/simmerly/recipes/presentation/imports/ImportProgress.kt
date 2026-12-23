package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.recipes.imports.domain.ImportError
import dev.juanrincon.simmerly.recipes.imports.domain.ImportJob
import dev.juanrincon.simmerly.recipes.imports.domain.ImportPhase
import dev.juanrincon.simmerly.recipes.imports.domain.ImportSource
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportAi
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportState
import dev.juanrincon.simmerly.theme.SimmerlyTheme
import kotlin.time.Clock

/** What is going on right now, in the server's own words when it has said something. */
internal fun ImportPhase.progressText(): String = when (this) {
    is ImportPhase.Running -> message ?: "Sending it to your server"
    ImportPhase.Reconnecting -> "The connection dropped. Looking for the recipe on your server"
    else -> "Finishing up"
}

/** The import being watched, step by step in the server's own words. */
@Composable
internal fun ImportProgress(job: ImportJob, onHide: () -> Unit, modifier: Modifier = Modifier) {
    val dialog = LocalInImportDialog.current
    val leaving = @Composable {
        FooterNote(Icons.Outlined.CloudDone, "You can leave. Your server finishes the import even if you close Simmerly.")
    }
    val finished = (job.phase as? ImportPhase.Running)?.finished.orEmpty()
    val current = job.phase.progressText()
    ImportScaffold(
        title = if (dialog) "Importing your recipe" else "",
        onBack = onHide,
        backIcon = Icons.Default.Close,
        backLabel = "Hide, the import keeps going",
        onClose = null,
        dismissLabel = null,
        modifier = modifier,
        note = if (dialog) null else leaving,
        action = {
            if (dialog) OutlinedButton(onClick = onHide) { Text("Hide") }
            else OutlinedButton(onClick = onHide, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Back to recipes") }
        },
    ) {
        if (!dialog) {
            Text("Importing your recipe", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        }
        SourceCard(job.source.text())
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            // Room for the steps to come, so the dialog doesn't grow with each one.
            modifier = Modifier.heightIn(min = 128.dp).padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            finished.forEach { Step(it, done = true) }
            Step(current, done = false)
        }
        if (dialog) leaving()
    }
}

@Composable
private fun Step(label: String, done: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        if (done) Icon(Icons.Default.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
        else CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (done) FontWeight.Normal else FontWeight.SemiBold,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** A link that gave no recipe, with the other ways to get at it. */
@Composable
internal fun LinkFailure(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dialog = LocalInImportDialog.current
    val error = state.error ?: return
    val site = error == ImportError.NoRecipe || error == ImportError.SiteUnreachable || error is ImportError.Rejected
    val headline = if (site || error == ImportError.Lost) "No recipe came back" else "This link wasn’t imported"
    val action = @Composable {
        when {
            !site -> PrimaryAction("Try again", onClick = { onEvent(RecipeImportIntent.ImportClicked) }, enabled = state.canImport)
            PAGE_BROWSER_SUPPORTED -> PrimaryAction("Open the page here", onOpenPage, icon = Icons.Outlined.TravelExplore)
            else -> PrimaryAction("Get it from my browser", onOpenPage, icon = Icons.Outlined.OpenInBrowser)
        }
    }
    ImportScaffold(
        title = if (dialog) headline else "Import from a link",
        // The dialog closes from here: it has no arrow back to the link.
        onBack = if (dialog) onClose else onBack,
        dismissLabel = "Close",
        action = if (dialog) action else null,
        modifier = modifier,
    ) {
        state.parsedUrl?.let { SourceCard(linkText(it)) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!dialog) Text(headline, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val body = when {
                !site -> error.text(ImportWay.Link)
                PAGE_BROWSER_SUPPORTED ->
                    "Some sites block servers like yours but open fine on your own device. Open the page here and Simmerly sends your server what you see."
                else -> "Some sites block servers like yours but open fine in your browser. Open the page there, save it, and Simmerly sends your server what you saw."
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (error as? ImportError.Rejected)?.message?.let { SmallText("Your server said: $it") }
        }
        if (!dialog) action()
        // Another way in only helps when the site is what got in the way.
        if (site) Column {
            SectionHeading("Other ways in", Modifier.padding(bottom = 8.dp))
            if (state.ai.enabled) {
                OtherWay(Icons.AutoMirrored.Outlined.Notes, "Paste the recipe’s text", "Copy it from the page, and AI sorts it out") {
                    onEvent(RecipeImportIntent.WayChanged(ImportWay.Text))
                }
            } else {
                OtherWay(Icons.Outlined.Code, "Paste the page’s code", "Its HTML, or the recipe’s JSON") {
                    onEvent(RecipeImportIntent.WayChanged(ImportWay.Text))
                }
            }
            if (state.ai.canReadPhotos) {
                OtherWay(Icons.Outlined.Screenshot, "Use screenshots", "AI reads them together as one recipe") {
                    onEvent(RecipeImportIntent.WayChanged(ImportWay.Photos))
                }
            }
        }
    }
}

@Composable
private fun OtherWay(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    HorizontalDivider()
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = { Text(sub) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title, fontWeight = FontWeight.Medium) }
}

@Preview
@Composable
private fun ImportProgressPreview() = SimmerlyTheme {
    ImportProgress(
        ImportJob(
            "1",
            ImportSource.Link("https://www.example.com/gochujang-noodles"),
            Clock.System.now(),
            ImportPhase.Running("Extracting recipe data", finished = listOf("Fetching webpage")),
        ),
        onHide = {},
    )
}

@Preview
@Composable
private fun LinkFailurePreview() = SimmerlyTheme {
    LinkFailure(
        RecipeImportState(
            url = "https://www.example.org/family-lasagna",
            error = ImportError.NoRecipe,
            ai = ImportAi(loaded = true, enabled = true, canReadPhotos = true),
        ),
        onEvent = {}, onBack = {}, onClose = {}, onOpenPage = {},
    )
}
