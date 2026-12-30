package purenav.app.gallery

import androidx.compose.foundation.lazy.grid.LazyGridState

fun LazyGridState.reveal(index: Int) {
    val visible = layoutInfo.visibleItemsInfo
    val cell = visible.find { it.index == index }
    val cellHeight = visible.firstOrNull()?.size?.height ?: 0
    val lowestTop = (layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding - cellHeight).coerceAtLeast(0)
    val top = when {
        cell == null -> lowestTop / 2
        cell.offset.y < 0 -> 0
        cell.offset.y > lowestTop -> lowestTop
        else -> return
    }
    requestScrollToItem(index, scrollOffset = -top)
}
