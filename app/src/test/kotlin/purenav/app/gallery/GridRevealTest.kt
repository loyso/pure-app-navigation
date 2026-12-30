package purenav.app.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-mdpi")
class GridRevealTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = LazyGridState()
    private var shown by mutableStateOf(true)

    @Test
    fun aCellInTheFreeAreaMovesNothing() = hiddenGrid(firstVisible = 0) {
        state.reveal(9)
        assertEquals(0, state.firstVisibleItemIndex)
    }

    @Test
    fun aCellUnderTheTopBarMovesJustBelowIt() = hiddenGrid(firstVisible = 30, scrolledPast = 30) {
        state.reveal(30)
        showGrid()
        assertEquals(0, topOf(30))
    }

    @Test
    fun aCellCutOffAtTheBottomMovesJustAboveTheBar() = hiddenGrid(firstVisible = 30, scrolledPast = 30) {
        state.reveal(45)
        showGrid()
        assertEquals(LOWEST, topOf(45))
    }

    @Test
    fun aCellFarAwayLandsInTheMiddle() = hiddenGrid(firstVisible = 0) {
        state.reveal(60)
        showGrid()
        assertEquals(CENTER, topOf(60))
    }

    @Test
    fun aCellInTheFirstRowLandsAtTheTop() = hiddenGrid(firstVisible = 60) {
        state.reveal(1)
        showGrid()
        assertEquals(0, topOf(1))
    }

    @Test
    fun aCellInTheLastRowLandsAtTheBottom() = hiddenGrid(firstVisible = 0) {
        state.reveal(98)
        showGrid()
        assertEquals(LOWEST, topOf(98))
    }

    private fun hiddenGrid(firstVisible: Int, scrolledPast: Int = 0, test: () -> Unit) {
        compose.setContent {
            if (shown) {
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.size(300.dp, 600.dp), state, PaddingValues(top = 40.dp, bottom = 60.dp)) {
                    items(99) { Box(Modifier.size(100.dp)) }
                }
            }
        }
        compose.runOnIdle { state.requestScrollToItem(firstVisible, scrolledPast) }
        compose.waitForIdle()
        shown = false
        compose.waitForIdle()
        test()
    }

    private fun showGrid() {
        shown = true
        compose.waitForIdle()
    }

    private fun topOf(index: Int) = state.layoutInfo.visibleItemsInfo.first { it.index == index }.offset.y

    private companion object {
        const val CENTER = 200
        const val LOWEST = 400
    }
}
