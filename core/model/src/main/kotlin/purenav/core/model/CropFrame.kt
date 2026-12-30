package purenav.core.model

import kotlin.math.abs
import kotlinx.serialization.Serializable

@Serializable
data class CropFrame(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun gripAt(x: Float, y: Float, reachX: Float, reachY: Float): CropGrip? {
        val isNear = x in left - reachX..right + reachX && y in top - reachY..bottom + reachY
        return if (isNear) CropGrip(edgeAt(x, left, right, reachX), edgeAt(y, top, bottom, reachY)) else null
    }

    fun dragged(grip: CropGrip, x: Float, y: Float, smallestWidth: Float, smallestHeight: Float): CropFrame {
        if (grip == CropGrip.Whole) {
            val alongX = x.coerceIn(-left, 1 - right)
            val alongY = y.coerceIn(-top, 1 - bottom)
            return CropFrame(left + alongX, top + alongY, right + alongX, bottom + alongY)
        }
        return CropFrame(
            left = if (grip.horizontal == CropEdge.Start) startMoved(left + x, right, smallestWidth) else left,
            top = if (grip.vertical == CropEdge.Start) startMoved(top + y, bottom, smallestHeight) else top,
            right = if (grip.horizontal == CropEdge.End) endMoved(right + x, left, smallestWidth) else right,
            bottom = if (grip.vertical == CropEdge.End) endMoved(bottom + y, top, smallestHeight) else bottom,
        )
    }

    companion object {
        val WholePhoto = CropFrame(0f, 0f, 1f, 1f)
    }
}

data class CropGrip(val horizontal: CropEdge?, val vertical: CropEdge?) {
    companion object {
        val Whole = CropGrip(horizontal = null, vertical = null)
    }
}

enum class CropEdge { Start, End }

private fun edgeAt(place: Float, start: Float, end: Float, reach: Float): CropEdge? {
    val toStart = abs(place - start)
    val toEnd = abs(place - end)
    return when {
        minOf(toStart, toEnd) > reach -> null
        toStart < toEnd -> CropEdge.Start
        else -> CropEdge.End
    }
}

private fun startMoved(start: Float, end: Float, smallest: Float) = start.coerceAtMost(end - smallest).coerceAtLeast(0f)

private fun endMoved(end: Float, start: Float, smallest: Float) = end.coerceAtLeast(start + smallest).coerceAtMost(1f)
