package purenav.app.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.times
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import kotlin.math.roundToInt
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.ThumbnailSize

class GridFlight(private val gridState: LazyGridState, private var size: ThumbnailSize, private val direction: LayoutDirection) {
    private var underway by mutableStateOf<Flight?>(null)
    private val pictures = mutableMapOf<MediaId, Painter>()

    val isUnderway: Boolean get() = underway != null

    fun isLeaving(new: ThumbnailSize): Boolean = isUnderway || new != size

    fun show(id: MediaId, picture: Painter) {
        pictures[id] = picture
    }

    fun forget(id: MediaId) {
        if (underway == null) pictures -= id
    }

    @Composable
    fun FlyOnChange(new: ThumbnailSize, items: List<MediaData>, motion: AnimationSpec<Float>) {
        DisposableEffect(new) {
            if (new != size) takeOff()
            size = new
            onDispose {}
        }
        LaunchedEffect(underway) {
            underway?.progress?.animateTo(1f, motion)
            land(items)
        }
    }

    fun ContentDrawScope.drawPhotos(items: List<MediaData>, gap: Float, empty: Color, isOpening: Boolean, frameOf: (MediaData) -> Painter?) {
        val flight = underway
        val cells = cells()
        if (flight == null || cells == null) return drawContent()
        for (index in flight.passengersTo(cells)) {
            val media = items.getOrNull(index) ?: continue
            val photo = flight.place(index, cells).translate(0f, topOfGrid()).deflate(gap)
            val drawnByTheOpening = isOpening && index == flight.opened
            if (!drawnByTheOpening && photo.overlaps(size.toRect())) drawPhoto(frameOf(media) ?: pictures[media.id], photo, empty)
        }
    }

    fun Modifier.opensWhatIsTouched(onOpen: (Int) -> Unit): Modifier = pointerInput(this@GridFlight) {
        awaitEachGesture {
            val finger = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val flight = underway?.takeIf { !gridState.isScrollInProgress } ?: return@awaitEachGesture
            val touched = photoAt(finger.position, flight) ?: return@awaitEachGesture
            flight.touched = touched
            flight.isTouchedWithoutCell = cells()?.indices?.contains(touched) == false
            val lifted = waitForUpOrCancellation(PointerEventPass.Initial)
            if (lifted == null) {
                flight.touched = null
                return@awaitEachGesture
            }
            lifted.consume()
            flight.opened = touched
            onOpen(touched)
        }
    }

    fun Modifier.whereItIsSeen(index: Int): Modifier = layout { measurable, constraints ->
        val flight = underway?.takeIf { it.touched == index }
        val cells = cells()
        if (flight == null || cells == null) {
            val photo = measurable.measure(constraints)
            layout(photo.width, photo.height) { photo.place(0, 0) }
        } else {
            val cell = cells.placeOf(index)
            val seen = flight.place(index, cells)
            val gaps = cell.width.roundToInt() - constraints.maxWidth
            val side = (seen.width.roundToInt() - gaps).coerceAtLeast(0)
            val photo = measurable.measure(Constraints.fixed(side, side))
            layout(constraints.maxWidth, constraints.maxHeight) { photo.place((seen.topLeft - cell.topLeft).round()) }
        }
    }

    fun isOnItsWayOut(index: Int): Boolean = underway?.let { it.isTouchedWithoutCell && it.touched == index } == true

    @Composable
    fun TouchedOnItsWayOut(items: List<MediaData>, gap: Float, frameOf: (MediaData) -> Painter?, photo: @Composable (MediaData, Painter, Modifier) -> Unit) {
        val flight = underway?.takeIf { it.isTouchedWithoutCell } ?: return
        val index = flight.touched ?: return
        val media = items.getOrNull(index) ?: return
        val picture = frameOf(media) ?: pictures[media.id] ?: return
        photo(media, picture, Modifier.layout { measurable, constraints ->
            val seen = cells()?.let { flight.place(index, it).translate(0f, topOfGrid()).deflate(gap) } ?: Rect.Zero
            val placed = measurable.measure(Constraints.fixed(seen.width.roundToInt(), seen.height.roundToInt()))
            layout(constraints.maxWidth, constraints.maxHeight) { placed.place(seen.topLeft.round()) }
        })
    }

    private fun photoAt(point: Offset, flight: Flight): Int? {
        val cells = cells() ?: return null
        val inGrid = point - Offset(0f, topOfGrid())
        return flight.passengersTo(cells).lastOrNull { flight.place(it, cells).contains(inGrid) }
    }

    private fun topOfGrid(): Float = -gridState.layoutInfo.viewportStartOffset.toFloat()

    private fun takeOff() {
        val cells = cells() ?: return
        val interrupted = underway
        underway = when (interrupted) {
            null -> Flight(cells.indices, cells::placeOf)
            else -> {
                val progress = interrupted.progress.value
                Flight(interrupted.passengers + cells.indices) { interrupted.place(it, cells, progress) }
            }
        }
    }

    private fun land(items: List<MediaData>) {
        if (underway == null) return
        underway = null
        val seen = cells()?.indices.orEmpty().mapNotNull { items.getOrNull(it)?.id }.toSet()
        pictures.keys.retainAll(seen)
    }

    private fun cells(): Cells? {
        val layout = gridState.layoutInfo
        val photos = layout.visibleItemsInfo.filter { it.key is Long }
        val first = photos.firstOrNull() ?: return null
        val nextColumn = if (direction == LayoutDirection.Ltr) first.size.width.toFloat() else -first.size.width.toFloat()
        return Cells(
            indices = photos.map { it.index }.toSet(),
            columns = layout.maxSpan,
            nextColumn = nextColumn,
            size = first.size.toSize(),
            origin = Offset(first.offset.x - first.column * nextColumn, first.offset.y - first.index / layout.maxSpan * first.size.height.toFloat()),
        )
    }

    private class Flight(val passengers: Set<Int>, val from: (Int) -> Rect) {
        val progress = Animatable(0f)
        var touched by mutableStateOf<Int?>(null)
        var opened by mutableStateOf<Int?>(null)
        var isTouchedWithoutCell by mutableStateOf(false)
        private var takeOff: Offset? = null

        fun passengersTo(cells: Cells): List<Int> = (passengers + cells.indices).sorted()

        fun place(index: Int, to: Cells, progress: Float = this.progress.value): Rect {
            val scrolled = to.origin - (takeOff ?: to.origin.also { takeOff = it })
            return lerp(from(index).translate(scrolled), to.placeOf(index), progress)
        }
    }

    private class Cells(val indices: Set<Int>, private val columns: Int, private val nextColumn: Float, private val size: Size, val origin: Offset) {
        fun placeOf(index: Int): Rect = Rect(origin + Offset(index % columns * nextColumn, index / columns * size.height), size)
    }
}

private fun DrawScope.drawPhoto(picture: Painter?, place: Rect, empty: Color) =
    if (picture == null) drawRect(empty, place.topLeft, place.size) else drawPhoto(picture, place)

fun DrawScope.drawPhoto(picture: Painter, place: Rect) {
    val natural = picture.intrinsicSize.takeIf { it.isSpecified } ?: place.size
    val whole = natural * ContentScale.Crop.computeScaleFactor(natural, place.size)
    clipRect(place.left, place.top, place.right, place.bottom) {
        translate(place.center.x - whole.width / 2, place.center.y - whole.height / 2) { with(picture) { draw(whole) } }
    }
}
