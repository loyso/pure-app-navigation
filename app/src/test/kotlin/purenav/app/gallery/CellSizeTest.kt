package purenav.app.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w500dp-h800dp-mdpi")
class CellSizeTest {
    @get:Rule(order = 0)
    val pictures = PicturesRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val gridState = LazyGridState()
    private var screenWidth by mutableStateOf(360)
    private var size by mutableStateOf(ThumbnailSize.Small)

    @Test
    fun onEveryPhoneTheSizesMakeFourThreeAndTwoInARow() {
        showGrid()
        listOf(360, 393, 411, 430).forEach { width ->
            screenWidth = width
            assertEquals(listOf(4, 3, 2), ThumbnailSize.entries.map(::columnsAt), "on a screen $width dp wide")
        }
    }

    @Test
    fun aCellThatGrowsAsksForASharperPicture() {
        showGrid()
        compose.waitForIdle()
        val small = pictures.askedWidths.getValue(1)
        size = ThumbnailSize.Large
        compose.waitForIdle()
        val large = pictures.askedWidths.getValue(1)
        assertTrue(large > small * 1.5, "asked for $small pixels, then for $large")
    }

    private fun columnsAt(new: ThumbnailSize): Int {
        size = new
        compose.waitForIdle()
        return gridState.layoutInfo.maxSpan
    }

    private fun showGrid() {
        val items = GridPhotos.Ready(photos(1, 2, 3, 4, 5, 6, 7, 8))
        compose.setContent {
            Box(Modifier.width(screenWidth.dp)) {
                GridContent(
                    state = GridUiState(Access.Granted, items, size = size),
                    onRequestAccess = {},
                    onOpenSettings = {},
                    onTryAgain = {},
                    onOpenViewer = {},
                    gridState = gridState,
                )
            }
        }
    }
}
