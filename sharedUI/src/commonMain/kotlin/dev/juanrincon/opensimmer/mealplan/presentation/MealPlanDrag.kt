package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import dev.juanrincon.opensimmer.core.presentation.GrabPointerIcon
import dev.juanrincon.opensimmer.core.presentation.GrabbingPointerIcon
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.LocalDate

/** One cell of the week board: a day, and the meals its row holds. */
internal data class PlanSlotKey(val date: LocalDate, val types: List<MealType>) {
    /** A snack dropped on "Sides and more" stays a snack; otherwise the row decides the meal. */
    fun typeFor(entry: MealPlanEntry): MealType = if (entry.type in types) entry.type else types.first()
}

/** The card being dragged over the week board. Positions are relative to [root]. */
@Stable
internal class PlanDragState {
    var entry by mutableStateOf<MealPlanEntry?>(null)
        private set
    var target by mutableStateOf<PlanSlotKey?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set

    /** Where the pointer holds the card, from its top left corner. */
    var grab = Offset.Zero
        private set

    var root: LayoutCoordinates? = null

    /** The scrolling area; the pointer near its edges scrolls it, and cells outside it can't be dropped on. */
    var viewport: LayoutCoordinates? = null
    private val slots = mutableMapOf<PlanSlotKey, LayoutCoordinates>()

    val slotWidth: Int? get() = slots.values.firstOrNull { it.isAttached }?.size?.width

    fun alphaOf(entry: MealPlanEntry): Float = if (this.entry?.id == entry.id) 0.4f else 1f

    fun place(slot: PlanSlotKey, coordinates: LayoutCoordinates) {
        slots[slot] = coordinates
    }

    fun forget(slot: PlanSlotKey) {
        slots.remove(slot)
    }

    fun start(entry: MealPlanEntry, card: LayoutCoordinates, position: Offset) {
        grab = position
        moveTo(card, position)
        this.entry = entry
    }

    fun moveTo(card: LayoutCoordinates, position: Offset) {
        val root = root?.takeIf { it.isAttached } ?: return
        if (!card.isAttached) return
        pointer = root.localPositionOf(card, position)
        retarget()
    }

    /** Finds the cell under the pointer; also needed when the board scrolls under a still pointer. */
    fun retarget() {
        target = if (boundsOf(viewport)?.contains(pointer) == true) {
            slots.entries.firstOrNull { boundsOf(it.value)?.contains(pointer) == true }?.key
        } else {
            null
        }
    }

    fun boundsOf(coordinates: LayoutCoordinates?): Rect? {
        val root = root?.takeIf { it.isAttached } ?: return null
        if (coordinates == null || !coordinates.isAttached) return null
        return root.localBoundingBoxOf(coordinates, clipBounds = false)
    }

    fun clear() {
        entry = null
        target = null
    }
}

/** Shows a closed hand for the whole drag; the pointer leaves the card, so the card's own icon stops applying. */
internal fun Modifier.planDragCursor(state: PlanDragState): Modifier {
    val dragging = state.entry != null
    return pointerHoverIcon(if (dragging) GrabbingPointerIcon else PointerIcon.Default, overrideDescendants = dragging)
}

@Composable
internal fun Modifier.planDropSlot(slot: PlanSlotKey, state: PlanDragState): Modifier {
    DisposableEffect(slot, state) { onDispose { state.forget(slot) } }
    return onGloballyPositioned { state.place(slot, it) }
}

/** A mouse drags the card straight away; a finger holds it first, so it can still scroll the board. */
@Composable
internal fun Modifier.planDraggable(
    entry: MealPlanEntry,
    state: PlanDragState,
    enabled: Boolean,
    onDrop: (MealPlanEntry, PlanSlotKey) -> Unit,
): Modifier {
    val currentEntry by rememberUpdatedState(entry)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val card = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (!enabled) return this
    return onGloballyPositioned { card[0] = it }.pointerHoverIcon(GrabPointerIcon).pointerInput(state, entry.id) {
        val mouseSlop = 4.dp.toPx()
        awaitEachGesture {
            // The card's own click has already consumed the press.
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type == PointerType.Mouse) {
                if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                while (true) {
                    val change = awaitDragOrCancellation(down.id) ?: return@awaitEachGesture
                    if (!change.pressed) return@awaitEachGesture
                    if ((change.position - down.position).getDistance() > mouseSlop) {
                        change.consume()
                        break
                    }
                }
            } else {
                awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            }
            val coordinates = card[0] ?: return@awaitEachGesture
            try {
                state.start(currentEntry, coordinates, down.position)
                val released = drag(down.id) { change ->
                    card[0]?.let { state.moveTo(it, change.position) }
                    change.consume()
                }
                val target = state.target
                if (released && target != null) currentOnDrop(currentEntry, target)
            } finally {
                // Also runs when the card leaves the board mid-drag.
                state.clear()
            }
        }
    }
}

/** The card under the pointer while dragging, as wide as a board cell. */
@Composable
internal fun PlanDragGhost(state: PlanDragState, card: @Composable (MealPlanEntry) -> Unit) {
    val entry = state.entry ?: return
    val width = state.slotWidth ?: return
    // Any-day cards are wider than a cell: keep the ghost under the pointer.
    val grab = Offset(state.grab.x.coerceAtMost(width * 0.8f), state.grab.y)
    Box(
        Modifier
            .absoluteOffset { (state.pointer - grab).round() }
            .width(with(LocalDensity.current) { width.toDp() })
            .shadow(8.dp, RoundedCornerShape(12.dp))
            .alpha(0.9f)
            .clearAndSetSemantics {},
    ) { card(entry) }
}

/** Scrolls the board while a card is held near an edge. */
@Composable
internal fun PlanDragAutoScroll(state: PlanDragState, vertical: ScrollState, horizontal: ScrollState) {
    val dragging = state.entry != null
    val density = LocalDensity.current
    LaunchedEffect(dragging, density) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { 48.dp.toPx() }
        val pixelsPerSecond = with(density) { 600.dp.toPx() }
        snapshotFlow {
            val pointer = state.pointer
            state.boundsOf(state.viewport)?.let { area ->
                edgeDirection(pointer.x, area.left, area.right, edge) to edgeDirection(pointer.y, area.top, area.bottom, edge)
            } ?: (0 to 0)
        }.collectLatest { [x, y] ->
            // Frames are only needed while the card is held at an edge.
            if (x == 0 && y == 0) return@collectLatest
            var last = withFrameNanos { it }
            while ((x != 0 && horizontal.canScroll(x)) || (y != 0 && vertical.canScroll(y))) {
                val now = withFrameNanos { it }
                val step = pixelsPerSecond * (now - last) / 1_000_000_000f
                last = now
                if (x != 0) horizontal.scrollBy(x * step)
                if (y != 0) vertical.scrollBy(y * step)
                state.retarget()
            }
        }
    }
}

private fun ScrollState.canScroll(direction: Int): Boolean = if (direction > 0) canScrollForward else canScrollBackward

private fun edgeDirection(position: Float, start: Float, end: Float, edge: Float): Int = when {
    position < start + edge -> -1
    position > end - edge -> 1
    else -> 0
}
