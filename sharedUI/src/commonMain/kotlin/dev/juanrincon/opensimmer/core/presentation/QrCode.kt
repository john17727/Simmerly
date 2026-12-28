package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import qrcode.QRCode

/**
 * A QR code for [text], dark modules on a transparent background: put it on white. Always black,
 * whatever the theme, because phone cameras read dark-on-light codes most reliably.
 */
@Composable
fun QrCode(text: String, contentDescription: String, modifier: Modifier = Modifier, color: Color = Color.Black) {
    val modules = remember(text) {
        QRCode.ofSquares().build(text).rawData.map { row -> BooleanArray(row.size) { row[it].dark } }
    }
    Canvas(
        modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    ) {
        val count = modules.size
        if (count == 0) return@Canvas
        val cell = minOf(size.width, size.height) / count
        // A hair of overlap so neighbouring modules don't show seams when the cell size isn't whole.
        val square = Size(cell + 0.5f, cell + 0.5f)
        modules.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                if (dark) drawRect(color, topLeft = Offset(x * cell, y * cell), size = square)
            }
        }
    }
}
