package purenav.app.about

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.insets.LocalSafeArea
import purenav.app.testing.captureScreenshot
import purenav.app.ui.PureTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class AboutContentScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private var backs = 0
    private var opened: License? = null

    @Test
    fun page() = capture("page")

    @Test
    @Config(qualifiers = "+night")
    fun pageAtNight() = capture("pageAtNight")

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h640dp-xhdpi")
    fun pageFromRightToLeft() = capture("pageFromRightToLeft")

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi")
    fun pageInRussianWithLargeText() {
        RuntimeEnvironment.setFontScale(2f)
        capture("pageInRussianWithLargeText")
    }

    @Test
    fun aLibraryOpensItsLicenseAndTheArrowGoesBack() {
        show()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Coil"))
        compose.onNodeWithText("Coil").performClick()
        assertEquals(License.Apache2, opened)
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    private fun capture(name: String) {
        show()
        compose.onRoot().captureScreenshot("AboutContent_$name")
    }

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalSafeArea provides WindowInsets(left = 0.dp, top = 40.dp, right = 0.dp, bottom = 48.dp)) {
            PureTheme { AboutContent("1.0", libraries, onBack = { backs++ }, onOpenLicense = { opened = it }) }
        }
    }
}
