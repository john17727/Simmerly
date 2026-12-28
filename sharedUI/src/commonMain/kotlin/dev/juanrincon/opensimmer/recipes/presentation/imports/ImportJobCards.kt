package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.import_import_didnt_work
import opensimmer.shared.generated.resources.import_import_finished
import opensimmer.shared.generated.resources.import_imported_and_failed
import opensimmer.shared.generated.resources.import_imported_count
import opensimmer.shared.generated.resources.import_importing_a_recipe
import opensimmer.shared.generated.resources.import_importing_links
import opensimmer.shared.generated.resources.import_links_waiting
import opensimmer.shared.generated.resources.import_looking_for_it_on_your_server
import opensimmer.shared.generated.resources.import_sending_it_to_your_server
import opensimmer.shared.generated.resources.import_waiting_explanation
import opensimmer.shared.generated.resources.import_youll_see_the_results_here_when
import kotlin.time.Clock

/** A card per import that is running, waiting, over or failed. The waiting links share one. */
@Composable
internal fun ImportJobCards(
    jobs: List<ImportJob>,
    onOpen: (ImportJob) -> Unit,
    onOpenReport: (reportId: String) -> Unit,
    onRemove: (ImportJob) -> Unit,
    modifier: Modifier = Modifier,
) {
    val waiting = jobs.filter { it.phase == ImportPhase.Waiting }
    var showWaiting by rememberSaveable { mutableStateOf(false) }
    if (showWaiting && waiting.isNotEmpty()) {
        WaitingLinksSheet(
            waiting = waiting,
            onOpen = {
                showWaiting = false
                onOpen(it)
            },
            onRemove = onRemove,
            onDismiss = { showWaiting = false },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        jobs.forEach { job ->
            val several = job.source as? ImportSource.Several
            when (val phase = job.phase) {
                is ImportPhase.Running -> if (several != null) {
                    JobCard(null, pluralStringResource(Res.plurals.import_importing_links, several.links.size, several.links.size), stringResource(Res.string.import_youll_see_the_results_here_when))
                } else {
                    JobCard(null, stringResource(Res.string.import_importing_a_recipe), (phase.message ?: stringResource(Res.string.import_sending_it_to_your_server)).trimEnd('.', '…') + "…") { onOpen(job) }
                }
                ImportPhase.Reconnecting -> JobCard(null, stringResource(Res.string.import_importing_a_recipe), stringResource(Res.string.import_looking_for_it_on_your_server)) { onOpen(job) }
                is ImportPhase.Finished -> {
                    val failed = phase.report.failed.size
                    JobCard(
                        Icons.Outlined.TaskAlt,
                        stringResource(Res.string.import_import_finished),
                        if (failed > 0) stringResource(Res.string.import_imported_and_failed, phase.report.imported.size, failed)
                        else stringResource(Res.string.import_imported_count, phase.report.imported.size),
                    ) { onOpenReport(phase.report.id) }
                }
                is ImportPhase.Failed -> JobCard(Icons.Outlined.ErrorOutline, stringResource(Res.string.import_import_didnt_work), job.source.text().title) { onOpen(job) }
                // The list says these are done with a message; waiting links come after the loop.
                is ImportPhase.Done, ImportPhase.Waiting -> Unit
            }
        }
        if (waiting.isNotEmpty()) {
            JobCard(Icons.Outlined.Schedule, pluralStringResource(Res.plurals.import_links_waiting, waiting.size, waiting.size), pluralStringResource(Res.plurals.import_waiting_explanation, waiting.size)) {
                showWaiting = true
            }
        }
    }
}

/** The cards of every import the Recipes tab knows about. */
@Composable
internal fun ImportJobCards(imports: RecipeImports, modifier: Modifier = Modifier) = ImportJobCards(
    jobs = imports.state.jobs,
    onOpen = { imports.onOpen(RecipeImportArgs(ImportWay.Link, jobId = it.id)) },
    onOpenReport = imports.onOpenReport,
    onRemove = { imports.onEvent(ImportHubIntent.Dismissed(it.id)) },
    modifier = modifier,
)

/** Whether [ImportJobCards] has anything to show. */
internal val List<ImportJob>.haveCards: Boolean get() = any { it.phase !is ImportPhase.Done }

/** [icon] null shows a spinner. */
@Composable
private fun JobCard(icon: ImageVector?, title: String, sub: String, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val color = scheme.primaryContainer.copy(alpha = 0.4f).compositeOver(scheme.surface)
    val content = @Composable {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).background(scheme.primaryContainer, MaterialTheme.shapes.small),
            ) {
                if (icon == null) CircularProgressIndicator(Modifier.size(22.dp), color = scheme.onPrimaryContainer, strokeWidth = 2.dp)
                else Icon(icon, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
    if (onClick != null) Surface(onClick = onClick, color = color, shape = MaterialTheme.shapes.medium, content = content)
    else Surface(color = color, shape = MaterialTheme.shapes.medium, content = content)
}

@Preview
@Composable
private fun ImportJobCardsPreview() {
    val link = ImportSource.Link("https://www.example.com/gochujang-noodles")
    fun job(id: String, source: ImportSource, phase: ImportPhase) = ImportJob(id, source, Clock.System.now(), phase)
    OpenSimmerTheme {
        ImportJobCards(
            jobs = listOf(
                job("1", link, ImportPhase.Running("Extracting recipe data")),
                job("2", ImportSource.Several(List(4) { link.url }), ImportPhase.Running()),
                job("3", ImportSource.Several(emptyList()), ImportPhase.Finished(ImportReport("r", null, false, emptyList()))),
                job("4", link, ImportPhase.Failed(ImportError.NoRecipe)),
                job("5", link, ImportPhase.Waiting),
            ),
            onOpen = {},
            onOpenReport = {},
            onRemove = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
