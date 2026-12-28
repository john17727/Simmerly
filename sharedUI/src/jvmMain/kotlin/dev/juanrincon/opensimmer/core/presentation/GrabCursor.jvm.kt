package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.BasicStroke
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Line2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BaseMultiResolutionImage
import java.awt.image.BufferedImage

// AWT has no grab cursors, so the hands are drawn here.
internal actual val GrabPointerIcon: PointerIcon by lazy { handCursor("grab", OpenHand) }

internal actual val GrabbingPointerIcon: PointerIcon by lazy { handCursor("grabbing", ClosedHand) }

/** Side of the square the hands are drawn on. */
private const val GRID = 32

/** A rounded bar, turned by [angle] degrees around its bottom centre. */
private class Finger(val x: Double, val top: Double, val bottom: Double, val width: Double, val angle: Double)

private class Hand(private val fingers: List<Finger>, private val palm: RoundRectangle2D, private val creases: List<Line2D>) {

    fun draw(size: Int): BufferedImage {
        val outline = Area(palm)
        fingers.forEach { finger ->
            val bar = RoundRectangle2D.Double(
                finger.x - finger.width / 2, finger.top, finger.width, finger.bottom - finger.top, finger.width, finger.width,
            )
            val turn = AffineTransform.getRotateInstance(Math.toRadians(finger.angle), finger.x, finger.bottom)
            outline.add(Area(turn.createTransformedShape(bar)))
        }
        return BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).also { image ->
            val g = image.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.scale(size / GRID.toDouble(), size / GRID.toDouble())
            // A white rim keeps the black outline visible on dark backgrounds.
            g.color = Color.WHITE
            g.stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(outline)
            g.fill(outline)
            g.color = Color.BLACK
            g.stroke = BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(outline)
            creases.forEach(g::draw)
            g.dispose()
        }
    }
}

private val OpenHand = Hand(
    fingers = listOf(
        Finger(x = 12.2, top = 8.0, bottom = 20.0, width = 3.0, angle = -12.0),
        Finger(x = 15.0, top = 6.2, bottom = 20.0, width = 3.0, angle = -3.0),
        Finger(x = 18.0, top = 6.8, bottom = 20.0, width = 3.0, angle = 5.0),
        Finger(x = 20.6, top = 9.4, bottom = 20.0, width = 2.8, angle = 14.0),
        Finger(x = 13.2, top = 14.0, bottom = 24.0, width = 3.2, angle = -46.0),
    ),
    palm = RoundRectangle2D.Double(10.8, 15.0, 11.4, 11.0, 7.0, 7.0),
    creases = emptyList(),
)

private val ClosedHand = Hand(
    fingers = listOf(
        Finger(x = 11.8, top = 11.4, bottom = 19.0, width = 3.4, angle = 0.0),
        Finger(x = 14.9, top = 10.4, bottom = 19.0, width = 3.4, angle = 0.0),
        Finger(x = 18.0, top = 10.6, bottom = 19.0, width = 3.4, angle = 0.0),
        Finger(x = 21.0, top = 11.8, bottom = 19.0, width = 3.2, angle = 0.0),
        Finger(x = 12.6, top = 15.4, bottom = 21.6, width = 3.4, angle = -35.0),
    ),
    palm = RoundRectangle2D.Double(10.4, 13.6, 12.2, 11.6, 7.0, 7.0),
    creases = listOf(
        Line2D.Double(13.4, 13.4, 13.4, 15.4),
        Line2D.Double(16.5, 13.0, 16.5, 15.4),
        Line2D.Double(19.5, 13.4, 19.5, 15.4),
    ),
)

private fun handCursor(name: String, hand: Hand): PointerIcon {
    if (GraphicsEnvironment.isHeadless()) return PointerIcon.Hand
    val toolkit = Toolkit.getDefaultToolkit()
    val best = toolkit.getBestCursorSize(GRID, GRID)
    // 0 means the platform has no custom cursors.
    if (best.width == 0 || best.height == 0) return PointerIcon.Hand
    val size = minOf(best.width, best.height)
    val image = hand.draw(size)
    val isMac = System.getProperty("os.name").startsWith("Mac", ignoreCase = true)
    return PointerIcon(
        toolkit.createCustomCursor(
            // macOS picks the sharper drawing on Retina screens.
            if (isMac) BaseMultiResolutionImage(image, hand.draw(size * 2)) else image,
            Point(size / 2, size / 2),
            name,
        ),
    )
}
