package purenav.app.gallery

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import purenav.core.model.ThumbnailSize

class Pinch(private var size: ThumbnailSize) {
    private var spread = 1f

    fun spreadBy(zoom: Float): ThumbnailSize? {
        spread *= zoom
        val next = ThumbnailSize.entries.getOrNull(if (spread > 1f) size.ordinal + 1 else size.ordinal - 1)
        if (next == null) {
            spread = 1f
            return null
        }
        val growth = next.smallestCell / size.smallestCell
        val isReached = if (growth > 1f) spread >= growth else spread <= growth
        if (!isReached) return null
        spread /= growth
        size = next
        return next
    }
}

fun Modifier.pinchable(size: () -> ThumbnailSize, onStart: (Offset) -> Unit, onSize: (ThumbnailSize) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val landed = awaitSecondFinger() ?: return@awaitEachGesture
        val zoomSoFar = awaitZoomPastSlop() ?: return@awaitEachGesture
        onStart(landed.middle())
        val pinch = Pinch(size())
        pinch.spreadBy(zoomSoFar)?.let(onSize)
        do {
            val event = awaitConsumed()
            pinch.spreadBy(event.calculateZoom())?.let(onSize)
        } while (event.fingers > 0)
    }
}

private suspend fun AwaitPointerEventScope.awaitSecondFinger(): PointerEvent? {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.fingers == 0) return null
        if (event.fingers > 1) return event.consumed()
    }
}

private suspend fun AwaitPointerEventScope.awaitZoomPastSlop(): Float? {
    var zoom = 1f
    var apart = 0f
    var pan = Offset.Zero
    while (true) {
        val event = awaitConsumed()
        if (event.fingers < 2) return null
        zoom *= event.calculateZoom()
        apart += event.diameter(useCurrent = true) - event.diameter(useCurrent = false)
        pan += event.calculatePan()
        val zoomed = abs(apart)
        val panned = pan.getDistance()
        if (maxOf(zoomed, panned) > viewConfiguration.touchSlop) return zoom.takeIf { zoomed >= panned }
    }
}

private suspend fun AwaitPointerEventScope.awaitConsumed(): PointerEvent = awaitPointerEvent(PointerEventPass.Initial).consumed()

private fun PointerEvent.consumed(): PointerEvent = also { event -> event.changes.forEach { it.consume() } }

private val PointerEvent.fingers: Int
    get() = changes.count { it.pressed }

private fun PointerEvent.middle(): Offset = changes.filter { it.pressed }.fold(Offset.Zero) { sum, finger -> sum + finger.position } / fingers.toFloat()

private fun PointerEvent.diameter(useCurrent: Boolean): Float = 2 * calculateCentroidSize(useCurrent)
