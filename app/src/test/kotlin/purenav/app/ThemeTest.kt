package purenav.app

import android.app.UiModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowInsetsControllerCompat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.data.LanguageSetting
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.ThemeSetting
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao
import purenav.core.model.MediaWire
import purenav.core.model.ThemeChoice
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeLanguageSetting
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao
import purenav.core.testing.FakeThemeSetting
import purenav.core.testing.FakeThumbnailSizeSetting

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class, PermissionModule::class, SettingsModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "notnight")
class ThemeTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..9L).map { MediaWire(it, "content://media/external/images/media/$it", 100, 100, 0, it, "image/jpeg", null) })

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val sizes: ThumbnailSizeSetting = FakeThumbnailSizeSetting()

    @BindValue
    val theme: ThemeSetting = FakeThemeSetting(initial = null)

    @BindValue
    val language: LanguageSetting = FakeLanguageSetting()

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    @Test
    fun nothingIsDrawnUntilTheThemeIsKnown() {
        compose.waitForIdle()
        assertTrue(compose.onRoot().fetchSemanticsNode().children.isEmpty())
        choose(ThemeChoice.Dark)
        assertTrue(hasLightBarIcons())
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()
    }

    @Test
    fun aThemeChosenInTheMenuWinsOverThePhonesAndTheMenuStaysOpen() {
        choose(ThemeChoice.System)
        assertFalse(hasLightBarIcons())
        val activity = compose.activity
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Dark").assertIsSelected()
        assertTrue(hasLightBarIcons())
        assertSame(activity, compose.activity)
    }

    @Test
    fun theThemeIsThereInTheFirstFrameOfARebuiltScreen() {
        choose(ThemeChoice.Dark)
        compose.activityRule.scenario.recreate()
        awaitTheMenu()
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()
        assertTrue(hasLightBarIcons())
    }

    @Test
    fun androidIsToldSoTheNextStartIsInTheChosenTheme() {
        val android = compose.activity.getSystemService(UiModeManager::class.java)
        choose(ThemeChoice.Dark)
        assertEquals(UiModeManager.MODE_NIGHT_YES, shadowOf(android).applicationNightMode)
        choose(ThemeChoice.Light)
        assertEquals(UiModeManager.MODE_NIGHT_NO, shadowOf(android).applicationNightMode)
        choose(ThemeChoice.System)
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, shadowOf(android).applicationNightMode)
    }

    @Test
    @Config(sdk = [30])
    fun beforeAndroid12TheChoiceStillWins() {
        choose(ThemeChoice.Dark)
        assertTrue(hasLightBarIcons())
    }

    private fun choose(choice: ThemeChoice) {
        runBlocking { theme.choose(choice) }
        awaitTheMenu()
    }

    private fun awaitTheMenu() {
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Menu").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun hasLightBarIcons(): Boolean =
        compose.activity.window.let { !WindowInsetsControllerCompat(it, it.decorView).isAppearanceLightStatusBars }
}
