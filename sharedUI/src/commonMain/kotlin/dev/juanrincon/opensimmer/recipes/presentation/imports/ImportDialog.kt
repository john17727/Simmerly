package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_close

/** Whether the import screens are drawn inside [ImportDialog] rather than filling the window. */
internal val LocalInImportDialog = staticCompositionLocalOf { false }

/**
 * Holds every step of an import on wide windows, so moving from one to the next never closes it.
 * A click outside doesn't close it either: that would lose what was typed. Things can be dropped
 * anywhere on the window, not just on the dialog.
 */
@Composable
internal fun ImportDialog(
    width: Dp,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    onDrop: (ImportDrop) -> Unit,
    onProblem: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        // Keys only arrive once something in the dialog has the focus.
        val focus = remember { FocusRequester() }
        if (DESKTOP_IMPORT) LaunchedEffect(Unit) { focus.requestFocus() }
        CompositionLocalProvider(LocalInImportDialog provides true) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.importDropTarget(onDrop, onProblem).fillMaxSize().imePadding()
                    .focusRequester(focus)
                    .onPreviewKeyEvent { event ->
                        val submits = event.type == KeyEventType.KeyDown &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                            (event.isCtrlPressed || event.isMetaPressed)
                        if (submits) onSubmit()
                        submits
                    }
                    .focusable(),
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(16.dp).widthIn(max = width).fillMaxWidth().heightIn(max = 840.dp),
                ) { content() }
            }
        }
    }
}

/** A step inside [ImportDialog]: a title, a form that scrolls if it must, and the buttons. */
@Composable
internal fun ImportDialogScaffold(
    title: String,
    /** Closes the whole dialog; null while there's nothing to close it with but the buttons. */
    onClose: (() -> Unit)?,
    snackbar: SnackbarHostState,
    dismissLabel: String?,
    onDismiss: () -> Unit,
    note: (@Composable () -> Unit)?,
    action: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 72.dp).padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                if (onClose != null) IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_close)) }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
                content = content,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
            ) {
                Box(Modifier.weight(1f)) { note?.invoke() }
                if (dismissLabel != null) TextButton(onClick = onDismiss) { Text(dismissLabel) }
                action?.invoke()
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }
}

/**
 * Two halves of a form: side by side in the dialog, where nothing should need scrolling, and one
 * after the other on a phone. [start] takes [startWeight] times the room of [end].
 */
@Composable
internal fun ColumnScope.FormColumns(
    start: @Composable ColumnScope.() -> Unit,
    startWeight: Float = 1f,
    end: (@Composable ColumnScope.() -> Unit)?,
) {
    if (!LocalInImportDialog.current) {
        start()
        end?.invoke(this)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(startWeight), content = start)
        if (end != null) Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f), content = end)
    }
}
