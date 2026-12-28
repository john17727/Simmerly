package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.rememberIs24HourClock
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportResult
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportReportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportReportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportReportState
import dev.juanrincon.opensimmer.recipes.presentation.edit.EditLayout
import dev.juanrincon.opensimmer.recipes.presentation.edit.rememberEditLayout
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.theme.amber
import org.jetbrains.compose.resources.stringResource
import org.orbitmvi.orbit.compose.collectAsState
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_try_again
import opensimmer.shared.generated.resources.import_back_to_recipes
import opensimmer.shared.generated.resources.import_close_results
import opensimmer.shared.generated.resources.import_didnt_work
import opensimmer.shared.generated.resources.import_get_it_from_my_browser
import opensimmer.shared.generated.resources.import_import_results
import opensimmer.shared.generated.resources.import_imported
import opensimmer.shared.generated.resources.import_of_imported
import opensimmer.shared.generated.resources.import_open_the_page_here
import opensimmer.shared.generated.resources.import_results_failed
import opensimmer.shared.generated.resources.import_trying_again
import kotlin.time.Clock

/** How a list of links went. */
@Composable
fun ImportReportRoute(
    viewModel: ImportReportViewModel,
    onNavigateBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenPage: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.collectAsState()
    ImportReportScreen(state, viewModel::onEvent, onNavigateBack, onOpenRecipe, onOpenPage, modifier)
}

@Composable
internal fun ImportReportScreen(
    state: ImportReportState,
    onEvent: (ImportReportIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenPage: (url: String) -> Unit,
    modifier: Modifier = Modifier,
    layout: EditLayout = rememberEditLayout(),
) {
    val report = state.report
    if (layout.wide) {
        WideReport(state, onEvent, onNavigateBack, onOpenRecipe, onOpenPage, layout, modifier)
        return
    }
    ImportScaffold(title = stringResource(Res.string.import_import_results), onBack = onNavigateBack, modifier = modifier) {
        if (report == null) {
            NoReport(state, onEvent, Modifier.align(Alignment.CenterHorizontally))
            return@ImportScaffold
        }
        ReportSummary(report)
        FailedLinks(state, report, onEvent, onOpenPage)
        ImportedRecipes(report, onOpenRecipe)
    }
}

/**
 * The results in a pane beside the library (foldable, in two columns when they fit) or the list
 * (desktop, in one), under a header of their own.
 */
@Composable
private fun WideReport(
    state: ImportReportState,
    onEvent: (ImportReportIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenPage: (url: String) -> Unit,
    layout: EditLayout,
    modifier: Modifier,
) {
    val report = state.report
    BoxWithConstraints(modifier) {
        val twoColumns = layout == EditLayout.Fold && maxWidth >= 680.dp
        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = if (layout == EditLayout.Desk) 40.dp else 16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 80.dp).padding(vertical = 8.dp),
            ) {
                IconButton(onClick = onNavigateBack) {
                    if (layout == EditLayout.Desk) Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_close_results))
                    else Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.import_back_to_recipes))
                }
                if (report != null) ReportSummary(report)
                else Text(stringResource(Res.string.import_import_results), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 8.dp, top = 8.dp, bottom = 24.dp),
            ) {
                when {
                    report == null -> NoReport(state, onEvent, Modifier.align(Alignment.CenterHorizontally))
                    twoColumns && report.failed.isNotEmpty() && report.imported.isNotEmpty() ->
                        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            Column(Modifier.weight(1f)) { ImportedRecipes(report, onOpenRecipe) }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                                FailedLinks(state, report, onEvent, onOpenPage)
                            }
                        }
                    else -> {
                        FailedLinks(state, report, onEvent, onOpenPage)
                        ImportedRecipes(report, onOpenRecipe)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSummary(report: ImportReport) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(Res.string.import_of_imported, report.imported.size, report.results.size),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        report.startedAt?.let {
            Text(
                it.dayAndTime(rememberIs24HourClock()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** While the results are on their way, or when they can't be had. */
@Composable
private fun NoReport(state: ImportReportState, onEvent: (ImportReportIntent) -> Unit, spinnerModifier: Modifier) {
    if (state.error == null) {
        CircularProgressIndicator(spinnerModifier.padding(top = 48.dp))
        return
    }
    ImportBanner(
        icon = Icons.Outlined.ErrorOutline,
        text = stringResource(Res.string.import_results_failed, state.error?.text(ImportWay.Several).orEmpty()),
        action = { TextButton(onClick = { onEvent(ImportReportIntent.Reload) }) { Text(stringResource(Res.string.common_try_again)) } },
    )
}

@Composable
private fun FailedLinks(
    state: ImportReportState,
    report: ImportReport,
    onEvent: (ImportReportIntent) -> Unit,
    onOpenPage: (url: String) -> Unit,
) {
    report.failed.forEach { FailedLink(it, retried = it.url in state.retried, onEvent, onOpenPage) }
}

@Composable
private fun ImportedRecipes(report: ImportReport, onOpenRecipe: (recipeId: String) -> Unit) {
    if (report.imported.isEmpty()) return
    Column {
        SectionHeading(stringResource(Res.string.import_imported), Modifier.padding(bottom = 4.dp))
        report.imported.forEach { ImportedRow(it, onOpenRecipe) }
    }
}

@Composable
private fun FailedLink(
    result: ImportResult,
    retried: Boolean,
    onEvent: (ImportReportIntent) -> Unit,
    onOpenPage: (url: String) -> Unit,
) {
    val [container, content] = amber()
    val url = result.url
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.medium) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = if (url == null) 12.dp else 4.dp),
        ) {
            Text(stringResource(Res.string.import_didnt_work), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(url?.let(ImportLinks::display) ?: result.message, style = MaterialTheme.typography.bodyMedium)
            if (url != null) Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = { onEvent(ImportReportIntent.TryAgain(url)) },
                    enabled = !retried,
                    colors = ButtonDefaults.textButtonColors(contentColor = content, disabledContentColor = content.copy(alpha = 0.6f)),
                ) { Text(if (retried) stringResource(Res.string.import_trying_again) else stringResource(Res.string.common_try_again)) }
                FilledTonalButton(
                    onClick = { onOpenPage(url) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) { Text(if (PAGE_BROWSER_SUPPORTED) stringResource(Res.string.import_open_the_page_here) else stringResource(Res.string.import_get_it_from_my_browser)) }
            }
        }
    }
}

@Composable
private fun ImportedRow(result: ImportResult, onOpenRecipe: (recipeId: String) -> Unit) {
    val recipe = result.recipe
    val label = recipe?.name ?: result.name ?: result.message
    val leading = @Composable { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) }
    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    HorizontalDivider()
    if (recipe == null) {
        ListItem(leadingContent = leading, colors = colors) { Text(label) }
    } else {
        ListItem(
            onClick = { onOpenRecipe(recipe.id) },
            leadingContent = leading,
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
            colors = colors,
        ) { Text(label) }
    }
}

@Preview
@Composable
private fun ImportReportPreview() = OpenSimmerTheme {
    fun ok(name: String) = ImportResult(true, name, null, "", ImportedRecipe(name, name, ""))
    ImportReportScreen(
        ImportReportState(
            isLoading = false,
            report = ImportReport(
                "1", Clock.System.now(), inProgress = false,
                results = listOf(
                    ok("Miso Salmon"),
                    ok("Shakshuka"),
                    ImportResult(false, null, "https://www.example.org/family-lasagna", "", null),
                ),
            ),
        ),
        onEvent = {}, onNavigateBack = {}, onOpenRecipe = {}, onOpenPage = {},
    )
}
