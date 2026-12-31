package purenav.app.gallery

import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Offset
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.ThumbnailSize

class GridAnchor(private val gridState: LazyGridState, private var size: ThumbnailSize) {
    private var held: HeldPhoto? = null

    fun hold(point: Offset, items: List<MediaData>) {
        held = photoNearest(point + Offset(0f, gridState.layoutInfo.viewportStartOffset.toFloat()), items)
    }

    fun release() {
        held = null
    }

    fun onSize(new: ThumbnailSize, items: List<MediaData>, cellHeight: Int) {
        if (new == size) return
        size = new
        val photo = held?.takeIf { it.isVisibleAmong(items) } ?: middlePhoto(items) ?: return
        held = photo
        gridState.requestScrollToItem(photo.indexIn(items), scrollOffset = cellHeight / 2 - photo.centerY)
    }

    private fun HeldPhoto.isVisibleAmong(items: List<MediaData>): Boolean {
        val index = indexIn(items)
        return gridState.layoutInfo.visibleItemsInfo.any { it.index == index }
    }

    private fun middlePhoto(items: List<MediaData>): HeldPhoto? {
        val layout = gridState.layoutInfo
        val middle = Offset(layout.viewportSize.width / 2f, (layout.viewportEndOffset - layout.afterContentPadding) / 2f)
        return photoNearest(middle, items)
    }

    private fun photoNearest(point: Offset, items: List<MediaData>): HeldPhoto? {
        val cell = gridState.layoutInfo.visibleItemsInfo
            .filter { it.index in items.indices }
            .minByOrNull { (Offset(it.centerX.toFloat(), it.centerY.toFloat()) - point).getDistance() }
        return cell?.let { HeldPhoto(items[it.index].id, it.centerY) }
    }

    private data class HeldPhoto(val id: MediaId, val centerY: Int) {
        fun indexIn(items: List<MediaData>) = items.indexOfFirst { it.id == id }
    }
}

private val LazyGridItemInfo.centerX get() = offset.x + size.width / 2

private val LazyGridItemInfo.centerY get() = offset.y + size.height / 2
