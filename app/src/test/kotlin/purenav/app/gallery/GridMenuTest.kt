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
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

@RunWith(RobolectricTestRunner::class)
class GridMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private var size by mutableStateOf(ThumbnailSize.Small)
    private var theme by mutableStateOf(ThemeChoice.System)
    private var aboutOpened = 0

    @Test
    fun closedUntilTheButtonIsPressed() {
        show()
        compose.onNode(isPopup()).assertDoesNotExist()
        open()
        compose.onNodeWithText("Medium").assertIsDisplayed()
    }

    @Test
    fun holdsTheSizesTheThemesAndAbout() {
        show()
        open()
        compose.onAllNodes(hasClickAction() and hasAnyAncestor(isPopup())).assertCountEquals(ThumbnailSize.entries.size + ThemeChoice.entries.size + 1)
        (ThumbnailSize.entries + ThemeChoice.entries).forEach {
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
    fun aThemeAndASizeAreChosenSideBySide() {
        show()
        open()
        compose.onNodeWithText("System").assertIsSelected()
        compose.onNodeWithText("Dark").performClick()
        assertEquals(ThemeChoice.Dark, theme)
        compose.onNodeWithText("Dark").assertIsSelected()
        compose.onNodeWithText("System").assertIsNotSelected()
        compose.onNodeWithText("Small").assertIsSelected()
    }

    @Test
    fun aboutClosesTheMenuAndOpensThePage() {
        show()
        open()
        compose.onNodeWithText("About").performClick()
        compose.onNode(isPopup()).assertDoesNotExist()
        assertEquals(1, aboutOpened)
    }

    @Test
    fun closedAfterARestore() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { GridMenu(size, onChooseSize = { size = it }, theme, onChooseTheme = { theme = it }, onOpenAbout = { aboutOpened++ }) }
        open()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(isPopup()).assertDoesNotExist()
    }

    private fun show() = compose.setContent { GridMenu(size, onChooseSize = { size = it }, theme, onChooseTheme = { theme = it }, onOpenAbout = { aboutOpened++ }) }

    private fun open() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.waitForIdle()
    }
}
