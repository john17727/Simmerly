package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.timeline.presentation.rememberCameraCapture
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.import_file_too_big
import opensimmer.shared.generated.resources.import_file_unreadable

/** [camera] is null where there is none to open. */
internal class ImportPhotoPickers(val choose: () -> Unit, val camera: (() -> Unit)?)

@Composable
internal fun rememberImportPhotoPickers(
    onPhotos: (List<ImportFile>) -> Unit,
    onProblem: (String) -> Unit,
): ImportPhotoPickers {
    val scope = rememberCoroutineScope()
    val read: (List<PlatformFile>) -> Unit = { files ->
        scope.launch {
            val photos = files.mapNotNull { it.toImportFile(onProblem, fallbackExtension = "jpg") }
            if (photos.isNotEmpty()) onPhotos(photos)
        }
    }
    val picker = rememberFilePickerLauncher(type = FileKitType.Image, mode = FileKitMode.Multiple()) { files -> files?.let(read) }
    val camera = rememberCameraCapture { read(listOf(it)) }
    return ImportPhotoPickers(choose = { picker.launch() }, camera = camera)
}

/** [withAi] also offers the documents that only AI can read. */
@Composable
internal fun rememberImportFilePicker(
    withAi: Boolean,
    onFile: (ImportFile) -> Unit,
    onProblem: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val picker = rememberFilePickerLauncher(
        type = FileKitType.File(extensions = if (withAi) WITHOUT_AI + WITH_AI else WITHOUT_AI),
    ) { file ->
        if (file != null) scope.launch { file.toImportFile(onProblem)?.let(onFile) }
    }
    return { picker.launch() }
}

/** A web page saved from a browser. */
@Composable
internal fun rememberSavedPagePicker(onPage: (ImportFile) -> Unit, onProblem: (String) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val picker = rememberFilePickerLauncher(type = FileKitType.File(extensions = SAVED_PAGE)) { file ->
        if (file != null) scope.launch { file.toImportFile(onProblem)?.let(onPage) }
    }
    return { picker.launch() }
}

/** The file in memory, or null after telling [onProblem] why not. */
internal suspend fun PlatformFile.toImportFile(onProblem: (String) -> Unit, fallbackExtension: String? = null): ImportFile? = try {
    if (size() > MAX_BYTES) {
        onProblem(getString(Res.string.import_file_too_big, name))
        null
    } else {
        val named = if (fallbackExtension != null && '.' !in name) "$name.$fallbackExtension" else name
        ImportFile(named, readBytes())
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    onProblem(getString(Res.string.import_file_unreadable, name))
    null
}

/** Everything [rememberImportFilePicker] can offer. */
internal val DOCUMENT_EXTENSIONS: Set<String> get() = WITHOUT_AI + WITH_AI

private val SAVED_PAGE = setOf("html", "htm")
private val WITHOUT_AI = setOf("zip", "html", "htm", "json")
private val WITH_AI = setOf("pdf", "doc", "docx", "odt", "rtf", "md", "txt")

/** Files are held in memory while they're sent, and few servers accept more. */
private const val MAX_BYTES = 100_000_000L

/** The outline of a place to add something. Compose's own border can't be dashed. */
internal fun Modifier.dashedBorder(color: Color, radius: Dp = 12.dp): Modifier = drawBehind {
    val width = 1.dp.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width * 2, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))),
    )
}
