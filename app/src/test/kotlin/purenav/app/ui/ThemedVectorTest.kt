package purenav.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.test.junit4.v2.createComposeRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.R
import purenav.core.model.ThemeChoice

@RunWith(RobolectricTestRunner::class)
class ThemedVectorTest {
    @get:Rule
    val compose = createComposeRule()

    private var theme by mutableStateOf(ThemeChoice.System)
    private lateinit var picture: ImageVector

    @Test
    @Config(qualifiers = "notnight")
    fun aThemeChosenInTheAppWinsOverALightPhone() = assertTheChoiceWins(ThemeChoice.Light, ThemeChoice.Dark)

    @Test
    @Config(qualifiers = "night")
    fun aThemeChosenInTheAppWinsOverADarkPhone() = assertTheChoiceWins(ThemeChoice.Dark, ThemeChoice.Light)

    private fun assertTheChoiceWins(phones: ThemeChoice, other: ThemeChoice) {
        compose.setContent { PureTheme(theme) { picture = themedVector(R.drawable.about_picture) } }
        val asThePhone = pictureIn(ThemeChoice.System)
        assertEquals(asThePhone, pictureIn(phones))
        assertNotEquals(asThePhone, pictureIn(other))
    }

    private fun pictureIn(choice: ThemeChoice): ImageVector {
        theme = choice
        compose.waitForIdle()
        return picture
    }
}
