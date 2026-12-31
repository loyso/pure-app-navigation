package purenav.app.ui

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.core.model.ThemeChoice

@RunWith(RobolectricTestRunner::class)
class PureThemeTest {
    @get:Rule
    val compose = createComposeRule()

    private var themeColor = Color.Unspecified

    @Test
    @Config(qualifiers = "notnight")
    fun byDayTheWindowAndTheLibrarysLightBackgroundAreBothLight() {
        assertEquals(expressiveLightColorScheme().background, themeBackground())
        assertTrue(themeColor.luminance() > LIGHT && windowBackground().luminance() > LIGHT)
    }

    @Test
    @Config(qualifiers = "night")
    fun atNightTheWindowAndTheLibrarysDarkBackgroundAreBothDark() {
        assertEquals(darkColorScheme().background, themeBackground())
        assertTrue(themeColor.luminance() < DARK && windowBackground().luminance() < DARK)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun darkIsDarkByDay() {
        assertEquals(darkColorScheme().background, themeBackground(ThemeChoice.Dark))
    }

    @Test
    @Config(qualifiers = "night")
    fun lightIsLightAtNight() {
        assertEquals(expressiveLightColorScheme().background, themeBackground(ThemeChoice.Light))
    }

    private fun themeBackground(theme: ThemeChoice = ThemeChoice.System): Color {
        compose.setContent { PureTheme(theme) { themeColor = MaterialTheme.colorScheme.background } }
        compose.waitForIdle()
        return themeColor
    }

    private fun windowBackground(): Color {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val value = TypedValue()
        ContextThemeWrapper(app, app.applicationInfo.theme).theme.resolveAttribute(android.R.attr.windowBackground, value, true)
        return Color(value.data)
    }

    private companion object {
        const val LIGHT = 0.9f
        const val DARK = 0.01f
    }
}
