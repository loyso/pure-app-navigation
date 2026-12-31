package purenav.app.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import purenav.app.R
import purenav.app.ui.Spacing
import purenav.core.model.CropFrame

@Composable
fun CropFrameLayer(frame: CropFrame, picture: () -> Rect, size: String, canMove: Boolean, onFrameMoved: (CropFrame) -> Unit, modifier: Modifier) {
    var moved by remember { mutableStateOf<CropFrame?>(null) }
    val shown = moved ?: frame
    val latest by rememberUpdatedState(shown)
    val latestOnFrameMoved by rememberUpdatedState(onFrameMoved)
    val touchTarget = LocalMinimumInteractiveComponentSize.current
    val shade = DrawerDefaults.scrimColor
    val line = MaterialTheme.colorScheme.primaryFixed
    val name = stringResource(R.string.crop_frame)
    Spacer(
        modifier
            .semantics {
                contentDescription = name
                stateDescription = size
            }
            .pointerInput(touchTarget, canMove) {
                if (!canMove) return@pointerInput
                val target = touchTarget.toPx()
                awaitEachGesture {
                    val finger = awaitFirstDown()
                    val photo = picture()
                    val start = latest
                    val at = finger.position - photo.topLeft
                    val grip = start.gripAt(at.x / photo.width, at.y / photo.height, target / 2 / photo.width, target / 2 / photo.height) ?: return@awaitEachGesture
                    finger.consume()
                    var way = Offset.Zero
                    drag(finger.id) { change ->
                        way += change.positionChange()
                        change.consume()
                        moved = start.dragged(grip, way.x / photo.width, way.y / photo.height, target / photo.width, target / photo.height)
                    }
                    moved?.let(latestOnFrameMoved)
                }
            }
            .drawBehind { drawCropFrame(picture(), shown, shade, line) },
    )
}

private fun DrawScope.drawCropFrame(photo: Rect, frame: CropFrame, shade: Color, line: Color) {
    val kept = Rect(
        left = photo.left + frame.left * photo.width,
        top = photo.top + frame.top * photo.height,
        right = photo.left + frame.right * photo.width,
        bottom = photo.top + frame.bottom * photo.height,
    )
    clipRect(kept.left, kept.top, kept.right, kept.bottom, ClipOp.Difference) { drawRect(shade, photo.topLeft, photo.size) }
    drawRect(line, kept.topLeft, kept.size, style = Stroke(DividerDefaults.Thickness.toPx()))
    val thickness = Spacing.insidePhoto.toPx()
    val length = Spacing.screenMargin.toPx()
    for ((corner, x, y) in listOf(Triple(kept.topLeft, 1, 1), Triple(kept.topRight, -1, 1), Triple(kept.bottomLeft, 1, -1), Triple(kept.bottomRight, -1, -1))) {
        val inner = corner + Offset(x * thickness / 2, y * thickness / 2)
        drawLine(line, Offset(corner.x, inner.y), Offset(corner.x + x * length, inner.y), thickness)
        drawLine(line, Offset(inner.x, corner.y), Offset(inner.x, corner.y + y * length), thickness)
    }
}
