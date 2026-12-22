package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportSwitch
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportSideEffect
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportState
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

/**
 * One way of importing a recipe, from its form to the recipe. The form gives way to the progress,
 * and for a link, to "No recipe came back". Leaving never stops an import.
 */
@Composable
fun RecipeImportScreen(
    args: RecipeImportArgs,
    onClose: () -> Unit,
    onImported: (recipeId: String) -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Starts with the link's page open here; closing the page then closes the screen. */
    openPage: Boolean = false,
    viewModel: RecipeImportViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.collectAsState()
    var browsing by rememberSaveable { mutableStateOf(openPage && PAGE_BROWSER_SUPPORTED) }
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is RecipeImportSideEffect.Imported -> onImported(effect.recipeId)
            RecipeImportSideEffect.Close -> onClose()
        }
    }
    val onEvent = viewModel::onEvent
    val job = state.job
    val url = state.parsedUrl
    when {
        job != null -> ImportProgress(job, onHide = { onEvent(RecipeImportIntent.HideClicked) }, modifier = modifier)
        browsing && url != null -> ImportBrowserScreen(
            url = url,
            canImport = !state.isSending,
            onImport = { html, pageUrl ->
                browsing = false
                onEvent(RecipeImportIntent.PageCaptured(html, pageUrl))
            },
            onClose = { if (openPage && state.error == null) onClose() else browsing = false },
            modifier = modifier,
        )
        state.showLinkFailure -> {
            val back = { onEvent(RecipeImportIntent.ErrorDismissed) }
            BackHandler(onBack = back)
            LinkFailure(state, onEvent, onBack = back, onOpenPage = { browsing = true }, modifier = modifier)
        }
        else -> ImportForm(state, onEvent, onClose, onOpenRecipe, modifier)
    }
}

@Composable
internal fun ImportForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // A picked file that can't be read, or is too big to send.
    val onProblem: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }
    when (state.way) {
        ImportWay.Link -> LinkForm(state, onEvent, onBack, onOpenRecipe, modifier)
        ImportWay.Photos -> PhotosForm(state, onEvent, onBack, onProblem, snackbar, modifier)
        ImportWay.Text -> TextForm(state, onEvent, onBack, modifier)
        ImportWay.File -> FileForm(state, onEvent, onBack, onProblem, snackbar, modifier)
        ImportWay.Several -> SeveralForm(state, onEvent, onBack, modifier)
    }
}

/** Why the last try failed, or why nothing can be sent now. The link screen has its own versions. */
@Composable
internal fun FormStatus(state: RecipeImportState) {
    if (state.isOffline) {
        ImportBanner(
            icon = Icons.Outlined.CloudOff,
            text = "Simmerly can’t reach your server right now. You can import this once you’re connected.",
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    state.error?.let { error ->
        ImportBanner(
            icon = Icons.Outlined.ErrorOutline,
            text = error.text(state.way),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

/** The switches that only matter when AI reads the recipe. */
@Composable
internal fun AiSwitches(state: RecipeImportState, onEvent: (RecipeImportIntent) -> Unit) {
    if (!state.showAiOptions) return
    Column {
        SwitchRow("Translate to ${state.language}", state.options.translate, { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.Translate)) })
        SwitchRow(
            "Create new tags and categories",
            state.options.createOrganizers,
            { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.CreateOrganizers)) },
            note = "Off, it only uses ones you already have",
        )
    }
}

/** Says who reads it: what is sent leaves the server for the AI provider. */
@Composable
internal fun AiNote(state: RecipeImportState) {
    if (!state.showAiOptions) return
    val name = if (state.way == ImportWay.Photos) state.ai.photoProvider else state.ai.provider
    FooterNote(
        Icons.Outlined.AutoAwesome,
        if (name != null) "Read by $name, the AI provider your group set up." else "Read by the AI provider your group set up.",
    )
}

@Composable
internal fun NoteField(value: String, placeholder: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Anything to add? (optional)") },
        placeholder = { Text(placeholder) },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
