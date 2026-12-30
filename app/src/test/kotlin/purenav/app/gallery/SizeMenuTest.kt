package purenav.app.gallery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
class SizeMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private var size by mutableStateOf(ThumbnailSize.Small)

    @Test
    fun closedUntilTheButtonIsPressed() {
        show()
        compose.onNode(isPopup()).assertDoesNotExist()
        open()
        compose.onNodeWithText("Medium").assertIsDisplayed()
    }

    @Test
    fun holdsTheThreeSizesAndNothingElse() {
        show()
        open()
        compose.onAllNodes(hasClickAction() and hasAnyAncestor(isPopup())).assertCountEquals(ThumbnailSize.entries.size)
        ThumbnailSize.entries.forEach {
            compose.onNodeWithText(it.name).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        }
    }

    @Test
    fun choosingMovesTheSelectionAndKeepsTheMenuOpen() {
        show()
        open()
        compose.onNodeWithText("Small").assertIsSelected()
        compose.onNodeWithText("Large").performClick()
        assertEquals(ThumbnailSize.Large, size)
        compose.onNodeWithText("Large").assertIsSelected()
        compose.onNodeWithText("Small").assertIsNotSelected()
    }

    @Test
    fun theChosenSizeStaysChosenWhenPressedAgain() {
        show()
        open()
        compose.onNodeWithText("Small").performClick()
        assertEquals(ThumbnailSize.Small, size)
        compose.onNodeWithText("Small").assertIsSelected()
    }

    @Test
    fun closedAfterARestore() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { SizeMenu(size, onChooseSize = { size = it }) }
        open()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(isPopup()).assertDoesNotExist()
    }

    private fun show() = compose.setContent { SizeMenu(size, onChooseSize = { size = it }) }

    private fun open() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.waitForIdle()
    }
}
