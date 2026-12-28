package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportFileKind
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportSwitch
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportSideEffect
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportState
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.kind
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.import_anything_to_add_optional
import opensimmer.shared.generated.resources.import_create_new_tags_and_categories
import opensimmer.shared.generated.resources.import_drop_saved_page
import opensimmer.shared.generated.resources.import_off_it_only_uses_ones_you
import opensimmer.shared.generated.resources.import_read_by_the_ai_provider_your
import opensimmer.shared.generated.resources.import_read_by_the_ai_provider_your_group
import opensimmer.shared.generated.resources.import_opensimmer_cant_reach_your_server_right_now
import opensimmer.shared.generated.resources.import_translate_to

@Composable
fun RecipeImportRoute(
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
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is RecipeImportSideEffect.Imported -> onImported(effect.recipeId)
            RecipeImportSideEffect.Close -> onClose()
        }
    }
    RecipeImportScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        onOpenRecipe = onOpenRecipe,
        modifier = modifier,
        openPage = openPage,
        startWithPicker = args.drop == null,
    )
}

/**
 * One way of importing a recipe, from its form to the recipe. The form gives way to the progress,
 * and for a link, to "No recipe came back". Leaving never stops an import.
 *
 * It fills the screen on a phone and is a dialog over what was there on wider windows, which
 * [ImportSceneStrategy] keeps in place. Folding the device moves between the two with the input kept.
 */
@Composable
internal fun RecipeImportScreen(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onClose: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Starts with the link's page open here; closing the page then closes the screen. */
    openPage: Boolean = false,
    /** Opens the file picker the first time the file form shows. */
    startWithPicker: Boolean = false,
) {
    var browsing by rememberSaveable { mutableStateOf(openPage) }
    // Up here rather than in the form, which is rebuilt when the device folds.
    var askForFile by rememberSaveable { mutableStateOf(startWithPicker) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // A picked file that can't be read, or is too big to send.
    val onProblem: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }
    val job = state.job
    val url = state.parsedUrl.takeIf { browsing && job == null }
    val onPage: (html: String, url: String) -> Unit = { html, pageUrl ->
        browsing = false
        onEvent(RecipeImportIntent.PageCaptured(html, pageUrl))
    }
    val closePage = { if (openPage && state.error == null) onClose() else browsing = false }
    if (url != null && PAGE_BROWSER_SUPPORTED) {
        // Never in the dialog: a web page wants all the room there is.
        ImportBrowserScreen(url, canImport = !state.isSending, onImport = onPage, onClose = closePage, modifier = modifier)
        return
    }
    val wantsPage = stringResource(Res.string.import_drop_saved_page)
    val onDrop: (ImportDrop) -> Unit = { drop ->
        val page = (drop as? ImportDrop.Document)?.file?.takeIf { it.kind == ImportFileKind.Page }
        when {
            url == null -> onEvent(RecipeImportIntent.Dropped(drop))
            page != null -> onPage(page.bytes.decodeToString(), url)
            else -> onProblem(wantsPage)
        }
    }
    val step = @Composable { stepModifier: Modifier ->
        when {
            job != null -> ImportProgress(job, onHide = { onEvent(RecipeImportIntent.HideClicked) }, modifier = stepModifier)
            url != null -> {
                BackHandler(onBack = closePage)
                BrowserSteps(
                    url = url,
                    onPage = { onPage(it.bytes.decodeToString(), url) },
                    onProblem = onProblem,
                    snackbar = snackbar,
                    onBack = closePage,
                    onClose = onClose,
                    modifier = stepModifier,
                )
            }
            state.showLinkFailure -> {
                val back = { onEvent(RecipeImportIntent.ErrorDismissed) }
                BackHandler(onBack = back)
                LinkFailure(state, onEvent, onBack = back, onClose = onClose, onOpenPage = { browsing = true }, modifier = stepModifier)
            }
            else -> ImportForm(
                state, onEvent, onClose, onOpenRecipe,
                askForFile = askForFile,
                onAsked = { askForFile = false },
                onProblem = onProblem,
                snackbar = snackbar,
                modifier = stepModifier,
            )
        }
    }
    if (isRecipeLibraryWidth()) {
        ImportDialog(
            width = when {
                job != null -> 520.dp
                url != null -> 600.dp
                state.showLinkFailure -> 560.dp
                state.way == ImportWay.Link -> 600.dp
                state.way == ImportWay.File -> 660.dp
                else -> 840.dp
            },
            onDismiss = { if (job != null) onEvent(RecipeImportIntent.HideClicked) else onClose() },
            onSubmit = { if (url == null && !state.showLinkFailure) onEvent(RecipeImportIntent.ImportClicked) },
            onDrop = onDrop,
            onProblem = onProblem,
        ) { step(Modifier) }
    } else {
        step(modifier.importDropTarget(onDrop, onProblem))
    }
}

@Composable
internal fun ImportForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the file picker straight away, on the file form. */
    askForFile: Boolean = false,
    onAsked: () -> Unit = {},
    onProblem: (String) -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    when (state.way) {
        ImportWay.Link -> LinkForm(state, onEvent, onBack, onOpenRecipe, snackbar, modifier)
        ImportWay.Photos -> PhotosForm(state, onEvent, onBack, onProblem, snackbar, modifier)
        ImportWay.Text -> TextForm(state, onEvent, onBack, snackbar, modifier)
        ImportWay.File -> FileForm(state, onEvent, onBack, onProblem, snackbar, askForFile, onAsked, modifier)
        ImportWay.Several -> SeveralForm(state, onEvent, onBack, snackbar, modifier)
    }
}

/** Why the last try failed, or why nothing can be sent now. The link screen has its own versions. */
@Composable
internal fun FormStatus(state: RecipeImportState) {
    if (state.isOffline) {
        ImportBanner(
            icon = Icons.Outlined.CloudOff,
            text = stringResource(Res.string.import_opensimmer_cant_reach_your_server_right_now),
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
        SwitchRow(stringResource(Res.string.import_translate_to, state.language), state.options.translate, { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.Translate)) })
        SwitchRow(
            stringResource(Res.string.import_create_new_tags_and_categories),
            state.options.createOrganizers,
            { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.CreateOrganizers)) },
            note = stringResource(Res.string.import_off_it_only_uses_ones_you),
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
        if (name != null) stringResource(Res.string.import_read_by_the_ai_provider_your, name) else stringResource(Res.string.import_read_by_the_ai_provider_your_group),
    )
}

@Composable
internal fun NoteField(value: String, placeholder: String, onChange: (String) -> Unit) {
    SyncedOutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(Res.string.import_anything_to_add_optional)) },
        placeholder = { Text(placeholder) },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview
@Composable
private fun RecipeImportPreview() = ImportPreview(RecipeImportState(url = "https://www.example.com/miso-salmon"))

@Preview
@Composable
private fun RecipeImportFailedPreview() =
    ImportPreview(RecipeImportState(url = "https://www.example.org/family-lasagna", error = ImportError.NoRecipe))

@Composable
private fun ImportPreview(state: RecipeImportState) = OpenSimmerTheme {
    RecipeImportScreen(state = state, onEvent = {}, onClose = {}, onOpenRecipe = {})
}
