package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import dev.juanrincon.simmerly.core.presentation.rememberIs24HourClock
import dev.juanrincon.simmerly.recipes.imports.domain.ImportLinks
import dev.juanrincon.simmerly.recipes.imports.domain.ImportReport
import dev.juanrincon.simmerly.recipes.imports.domain.ImportResult
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.simmerly.recipes.imports.presentation.ImportReportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportReportIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportReportState
import dev.juanrincon.simmerly.theme.SimmerlyTheme
import dev.juanrincon.simmerly.theme.amber
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import kotlin.time.Clock

/** How a list of links went. */
@Composable
fun ImportReportScreen(
    reportId: String,
    onNavigateBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenPage: (url: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportReportViewModel = koinViewModel { parametersOf(reportId) },
) {
    val state by viewModel.collectAsState()
    ImportReportContent(state, viewModel::onEvent, onNavigateBack, onOpenRecipe, onOpenPage, modifier)
}

@Composable
internal fun ImportReportContent(
    state: ImportReportState,
    onEvent: (ImportReportIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenPage: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ImportScaffold(title = "Import results", onBack = onNavigateBack, modifier = modifier) {
        val report = state.report
        when {
            report != null -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${report.imported.size} of ${report.results.size} imported",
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
                report.failed.forEach { FailedLink(it, retried = it.url in state.retried, onEvent, onOpenPage) }
                if (report.imported.isNotEmpty()) Column {
                    SectionHeading("Imported", Modifier.padding(bottom = 4.dp))
                    report.imported.forEach { ImportedRow(it, onOpenRecipe) }
                }
            }
            state.error != null -> ImportBanner(
                icon = Icons.Outlined.ErrorOutline,
                text = "Couldn’t get the results. ${state.error?.text(ImportWay.Several).orEmpty()}",
                action = { TextButton(onClick = { onEvent(ImportReportIntent.Reload) }) { Text("Try again") } },
            )
            else -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(top = 48.dp))
        }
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
            Text("Didn’t work", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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
                ) { Text(if (retried) "Trying again" else "Try again") }
                if (PAGE_BROWSER_SUPPORTED) FilledTonalButton(
                    onClick = { onOpenPage(url) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) { Text("Open the page here") }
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
private fun ImportReportPreview() = SimmerlyTheme {
    fun ok(name: String) = ImportResult(true, name, null, "", ImportedRecipe(name, name, ""))
    ImportReportContent(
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
