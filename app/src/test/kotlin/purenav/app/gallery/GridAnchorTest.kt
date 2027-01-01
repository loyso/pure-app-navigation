package purenav.app.gallery

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.insets.LocalSafeArea
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h800dp-mdpi")
class GridAnchorTest {
    @get:Rule(order = 0)
    val pictures = PicturesRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val gridState = LazyGridState()
    private var items by mutableStateOf(photos(*LongArray(400) { it + 1L }))
    private var size by mutableStateOf(ThumbnailSize.Small)

    @Test
    fun theMiddlePhotoStaysInTheMiddleAtEverySize() {
        showGridAt(200)
        val middle = middlePhoto()
        val height = centerOf(middle)
        listOf(ThumbnailSize.Large, ThumbnailSize.Medium, ThumbnailSize.Small, ThumbnailSize.Medium).forEach {
            choose(it)
            assertTrue(abs(centerOf(middle) - height) <= 1, "photo $middle was at $height, at $it it is at ${centerOf(middle)}")
        }
    }

    @Test
    fun thereAndBackManyTimesEndsWhereItBegan() {
        showGridAt(200)
        val before = position()
        repeat(5) {
            choose(ThumbnailSize.Medium)
            choose(ThumbnailSize.Large)
            choose(ThumbnailSize.Small)
        }
        assertEquals(before, position())
    }

    @Test
    fun theStartOfTheGalleryStaysTheStart() {
        showGridAt(0)
        choose(ThumbnailSize.Large)
        choose(ThumbnailSize.Small)
        assertEquals(0 to 0, position())
    }

    @Test
    fun theEndOfTheGalleryIsStillThereAfterComingBack() {
        showGridAt(399)
        val before = position()
        choose(ThumbnailSize.Large)
        choose(ThumbnailSize.Small)
        assertEquals(before, position())
    }

    @Test
    fun scrollingPicksANewMiddle() {
        showGridAt(200)
        val first = middlePhoto()
        choose(ThumbnailSize.Large)
        compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> assertTrue(scroll(0f, 2_000f)) }
        compose.waitForIdle()
        val second = middlePhoto()
        assertNotEquals(first, second)
        choose(ThumbnailSize.Small)
        assertEquals(second, middlePhoto(among = listOf(second)))
    }

    @Test
    fun aGridMovedWithoutAFingerPicksANewMiddle() {
        showGridAt(200)
        choose(ThumbnailSize.Large)
        compose.runOnIdle { gridState.requestScrollToItem(20) }
        compose.waitForIdle()
        val middle = middlePhoto()
        val height = centerOf(middle)
        choose(ThumbnailSize.Medium)
        assertTrue(abs(centerOf(middle) - height) <= 1)
    }

    @Test
    fun aPhotoAddedAboveDoesNotMoveTheMiddle() {
        showGridAt(200)
        val middle = middlePhoto()
        choose(ThumbnailSize.Large)
        val height = centerOf(middle)
        items = photos(1_000) + items
        choose(ThumbnailSize.Medium)
        assertTrue(abs(centerOf(middle) - height) <= 1)
    }

    @Test
    fun aDeletedMiddlePhotoIsReplacedByItsNeighbour() {
        showGridAt(200)
        val middle = middlePhoto()
        choose(ThumbnailSize.Large)
        items = items.filter { it.id.value != middle }
        choose(ThumbnailSize.Medium)
        assertTrue(abs(middlePhoto() - middle) <= 3)
    }

    private fun showGridAt(index: Int) {
        compose.setContent {
            CompositionLocalProvider(LocalSafeArea provides WindowInsets(0.dp, 40.dp, 0.dp, 48.dp)) {
                GridContent(
                    state = GridUiState(Access.Granted, GridPhotos.Ready(items), size = size),
                    onRequestAccess = {},
                    onOpenSettings = {},
                    onTryAgain = {},
                    onOpenViewer = {},
                    gridState = gridState,
                )
            }
        }
        compose.runOnIdle { gridState.requestScrollToItem(index) }
        compose.waitForIdle()
    }

    private fun choose(new: ThumbnailSize) {
        size = new
        compose.waitForIdle()
    }

    private fun position() = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset

    private fun middlePhoto(among: List<Long>? = null): Long {
        val layout = gridState.layoutInfo
        val middle = (layout.viewportEndOffset - layout.afterContentPadding) / 2
        return layout.visibleItemsInfo
            .filter { among == null || it.key in among }
            .minBy { abs(it.offset.y + it.size.height / 2 - middle) + abs(it.offset.x + it.size.width / 2 - layout.viewportSize.width / 2) }
            .key as Long
    }

    private fun centerOf(id: Long): Int = gridState.layoutInfo.visibleItemsInfo.first { it.key == id }.let { it.offset.y + it.size.height / 2 }
}
