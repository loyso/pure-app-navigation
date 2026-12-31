package purenav.app.permission

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.core.data.AccessDialog

@RunWith(RobolectricTestRunner::class)
class AccessNeededTest {
    @get:Rule
    val compose = createComposeRule()

    private var asked = 0
    private var opened = 0

    @Test
    fun anExpectedDialogOffersOnlyToAsk() {
        show(AccessDialog.Expected)
        compose.onNodeWithText("Allow access").performClick()
        compose.onNodeWithText("Open settings").assertDoesNotExist()
        assertEquals(1 to 0, asked to opened)
    }

    @Test
    fun aDoubtfulDialogOffersBoth() {
        show(AccessDialog.Doubtful)
        compose.onNodeWithText("Allow access").assertIsDisplayed()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(0 to 1, asked to opened)
    }

    @Test
    fun aBlockedDialogOffersOnlySettings() {
        show(AccessDialog.Blocked)
        compose.onNodeWithText("Allow access").assertDoesNotExist()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(0 to 1, asked to opened)
    }

    private fun show(dialog: AccessDialog) {
        compose.setContent { AccessNeeded("Allow access to show your photos and videos here", dialog, { asked++ }, { opened++ }) }
    }
}
