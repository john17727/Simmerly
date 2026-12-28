package dev.juanrincon.opensimmer.recipes.presentation.imports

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
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportText
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportAi
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_try_again
import opensimmer.shared.generated.resources.import_ai_reads_them_together_as_one
import opensimmer.shared.generated.resources.import_back_to_recipes
import opensimmer.shared.generated.resources.import_copy_it_from_the_page_and
import opensimmer.shared.generated.resources.import_get_it_from_my_browser
import opensimmer.shared.generated.resources.import_hide
import opensimmer.shared.generated.resources.import_hide_the_import_keeps_going
import opensimmer.shared.generated.resources.import_import_from_a_link
import opensimmer.shared.generated.resources.import_importing_your_recipe
import opensimmer.shared.generated.resources.import_its_html_or_the_recipes_json
import opensimmer.shared.generated.resources.import_no_recipe_came_back
import opensimmer.shared.generated.resources.import_open_the_page_here
import opensimmer.shared.generated.resources.import_other_ways_in
import opensimmer.shared.generated.resources.import_paste_the_pages_code
import opensimmer.shared.generated.resources.import_paste_the_recipes_text
import opensimmer.shared.generated.resources.import_some_sites_block_servers_like_yours
import opensimmer.shared.generated.resources.import_some_sites_block_servers_like_yours_but
import opensimmer.shared.generated.resources.import_this_link_wasnt_imported
import opensimmer.shared.generated.resources.import_use_screenshots
import opensimmer.shared.generated.resources.import_you_can_leave_your_server_finishes
import opensimmer.shared.generated.resources.import_your_server_said
import kotlin.time.Clock

@Composable
internal fun ImportPhase.progressText(): String = ImportText.progress(this).asString()

/** The import being watched, step by step in the server's own words. */
@Composable
internal fun ImportProgress(job: ImportJob, onHide: () -> Unit, modifier: Modifier = Modifier) {
    val dialog = LocalInImportDialog.current
    val leaving = @Composable {
        FooterNote(Icons.Outlined.CloudDone, stringResource(Res.string.import_you_can_leave_your_server_finishes))
    }
    val finished = (job.phase as? ImportPhase.Running)?.finished.orEmpty()
    val current = job.phase.progressText()
    ImportScaffold(
        title = if (dialog) stringResource(Res.string.import_importing_your_recipe) else "",
        onBack = onHide,
        backIcon = Icons.Default.Close,
        backLabel = stringResource(Res.string.import_hide_the_import_keeps_going),
        onClose = null,
        dismissLabel = null,
        modifier = modifier,
        note = if (dialog) null else leaving,
        action = {
            if (dialog) OutlinedButton(onClick = onHide) { Text(stringResource(Res.string.import_hide)) }
            else OutlinedButton(onClick = onHide, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.import_back_to_recipes)) }
        },
    ) {
        if (!dialog) {
            Text(stringResource(Res.string.import_importing_your_recipe), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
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
        if (done) Icon(Icons.Default.CheckCircle, contentDescription = stringResource(Res.string.common_done), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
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
    val headline = if (site || error == ImportError.Lost) stringResource(Res.string.import_no_recipe_came_back) else stringResource(Res.string.import_this_link_wasnt_imported)
    val action = @Composable {
        when {
            !site -> PrimaryAction(stringResource(Res.string.common_try_again), onClick = { onEvent(RecipeImportIntent.ImportClicked) }, enabled = state.canImport)
            PAGE_BROWSER_SUPPORTED -> PrimaryAction(stringResource(Res.string.import_open_the_page_here), onOpenPage, icon = Icons.Outlined.TravelExplore)
            else -> PrimaryAction(stringResource(Res.string.import_get_it_from_my_browser), onOpenPage, icon = Icons.Outlined.OpenInBrowser)
        }
    }
    ImportScaffold(
        title = if (dialog) headline else stringResource(Res.string.import_import_from_a_link),
        // The dialog closes from here: it has no arrow back to the link.
        onBack = if (dialog) onClose else onBack,
        dismissLabel = stringResource(Res.string.common_close),
        action = if (dialog) action else null,
        modifier = modifier,
    ) {
        state.parsedUrl?.let { SourceCard(linkText(it)) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!dialog) Text(headline, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val body = when {
                !site -> error.text(ImportWay.Link)
                PAGE_BROWSER_SUPPORTED ->
                    stringResource(Res.string.import_some_sites_block_servers_like_yours)
                else -> stringResource(Res.string.import_some_sites_block_servers_like_yours_but)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (error as? ImportError.Rejected)?.message?.let { SmallText(stringResource(Res.string.import_your_server_said, it)) }
        }
        if (!dialog) action()
        // Another way in only helps when the site is what got in the way.
        if (site) Column {
            SectionHeading(stringResource(Res.string.import_other_ways_in), Modifier.padding(bottom = 8.dp))
            if (state.ai.enabled) {
                OtherWay(Icons.AutoMirrored.Outlined.Notes, stringResource(Res.string.import_paste_the_recipes_text), stringResource(Res.string.import_copy_it_from_the_page_and)) {
                    onEvent(RecipeImportIntent.WayChanged(ImportWay.Text))
                }
            } else {
                OtherWay(Icons.Outlined.Code, stringResource(Res.string.import_paste_the_pages_code), stringResource(Res.string.import_its_html_or_the_recipes_json)) {
                    onEvent(RecipeImportIntent.WayChanged(ImportWay.Text))
                }
            }
            if (state.ai.canReadPhotos) {
                OtherWay(Icons.Outlined.Screenshot, stringResource(Res.string.import_use_screenshots), stringResource(Res.string.import_ai_reads_them_together_as_one)) {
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
private fun ImportProgressPreview() = OpenSimmerTheme {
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
private fun LinkFailurePreview() = OpenSimmerTheme {
    LinkFailure(
        RecipeImportState(
            url = "https://www.example.org/family-lasagna",
            error = ImportError.NoRecipe,
            ai = ImportAi(loaded = true, enabled = true, canReadPhotos = true),
        ),
        onEvent = {}, onBack = {}, onClose = {}, onOpenPage = {},
    )
}
