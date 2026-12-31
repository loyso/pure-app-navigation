package purenav.app

import android.Manifest
import android.content.pm.PackageManager
import android.window.OnBackInvokedCallback
import androidx.activity.BackEventCompat
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao
import purenav.core.model.MediaWire
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class, PermissionModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..60L).map(::wire))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    @Test
    fun startsOnTheGridWithTheGallerysPhotos() {
        awaitPhoto("Photo 60")
        compose.onNodeWithContentDescription("Photo 58").assertIsDisplayed()
    }

    @Test
    fun tapOpensTheViewer() {
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
    }

    @Test
    fun anOpeningPhotoGrowsFromItsCell() {
        awaitPhoto("Photo 59")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Photo 59").performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        val photo = compose.onNodeWithContentDescription(VIEWED).fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(photo.width < screen.width * 0.9f, "photo ${photo.width} wide mid-flight on a ${screen.width} screen")
    }

    @Test
    fun backReturnsToTheGrid() {
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription(VIEWED).assertDoesNotExist()
    }

    @Test
    fun aBackSwipeShowsTheGridUnderThePhotoAndCancellingKeepsThePhoto() {
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 400f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 59").assertExists()
        compose.onNodeWithContentDescription(VIEWED).assertExists()
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        compose.waitForIdle()
        awaitPhoto(VIEWED)
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(300f, 400f, 0.8f, BackEventCompat.EDGE_LEFT))
            dispatcher.onBackPressed()
        }
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription(VIEWED).assertDoesNotExist()
    }

    @Test
    fun theViewerSurvivesActivityRecreation() {
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        compose.activityRule.scenario.recreate()
        awaitPhoto(VIEWED)
    }

    @Test
    fun backFromTheViewerKeepsTheGridWhereItWas() {
        awaitPhoto("Photo 60")
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Photo 5"))
        compose.onNodeWithContentDescription("Photo 5").performClick()
        awaitPhoto("Photo 5, 100 × 100")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        awaitPhoto("Photo 5")
        compose.onNodeWithContentDescription("Photo 5").assertIsDisplayed()
        compose.onNodeWithContentDescription("Photo 60").assertDoesNotExist()
    }

    @Test
    fun backOnTheGridLeavesTheApp() {
        awaitPhoto("Photo 60")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun backClosesTheMenuAndNotTheApp() {
        awaitPhoto("Photo 60")
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Large").assertIsDisplayed()
        pressBackInTheTopWindow()
        compose.waitForIdle()
        compose.onNode(isPopup()).assertDoesNotExist()
        assertFalse(compose.activity.isFinishing)
        compose.onNodeWithContentDescription("Photo 60").assertIsDisplayed()
    }

    @Test
    fun aSizeChosenInTheMenuGrowsThePhotosAndSurvivesARebuiltScreen() {
        awaitPhoto("Photo 60")
        val small = photoWidth()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Large").performClick()
        compose.waitUntil(5_000) { photoWidth() > small }
        val large = photoWidth()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5_000) { photos().isNotEmpty() }
        assertEquals(large, photoWidth())
    }

    @Test
    fun aboutOpensFromTheMenuSurvivesARebuiltScreenAndGoesBackToTheGrid() {
        awaitPhoto("Photo 60")
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("About").performClick()
        compose.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        awaitPhoto("Photo 60")
        compose.waitForIdle()
        compose.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertDoesNotExist()
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
    }

    @Test
    fun theAppCannotUseTheInternetAsAboutSays() {
        val packages = compose.activity.packageManager
        val app = packages.getPackageInfo(compose.activity.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(Manifest.permission.INTERNET in app.requestedPermissions.orEmpty())
    }

    @Test
    fun thePhotoScreenHasNoMenu() {
        awaitPhoto("Photo 59")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Menu").assertDoesNotExist()
    }

    @Test
    fun photosStartBelowTheStatusBarAndStayThereWhileAPhotoFliesBack() {
        awaitPhoto("Photo 60")
        showBars(top = 60, bottom = 40)
        val resting = topOf("Photo 60")
        assertTrue(resting >= 60f, "first row at $resting under a status bar of 60")
        compose.onNodeWithContentDescription("Photo 59").performClick()
        awaitPhoto(VIEWED)
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        val tops = List(30) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasContentDescription("Photo 60")).fetchSemanticsNodes().map { it.boundsInRoot.top }
        }.flatten()
        assertEquals(setOf(resting), tops.toSet())
    }

    @Test
    @Config(qualifiers = "notnight")
    fun barIconsAreDarkByDay() {
        assertTrue(bars().isAppearanceLightStatusBars)
        assertTrue(bars().isAppearanceLightNavigationBars)
    }

    @Test
    @Config(qualifiers = "night")
    fun barIconsAreLightAtNight() {
        assertFalse(bars().isAppearanceLightStatusBars)
        assertFalse(bars().isAppearanceLightNavigationBars)
    }

    private fun bars() = WindowInsetsControllerCompat(compose.activity.window, compose.activity.window.decorView)

    private fun showBars(top: Int, bottom: Int) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, top, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
    }

    private fun pressBackInTheTopWindow() {
        val popup = compose.onNode(isPopup()).fetchSemanticsNode().root as ViewRootForTest
        compose.runOnUiThread {
            val window = popup.view.rootView.findOnBackInvokedDispatcher()
            ReflectionHelpers.callInstanceMethod<OnBackInvokedCallback>(window, "getTopCallback").onBackInvoked()
        }
    }

    private fun photoWidth(): Float = photos().maxOf { it.boundsInRoot.width }

    private fun photos() = compose.onAllNodes(hasContentDescription("Photo ", substring = true)).fetchSemanticsNodes()

    private fun topOf(description: String): Float =
        compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot.top

    private fun awaitPhoto(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun wire(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, id, "image/jpeg", null)

    private companion object {
        const val VIEWED = "Photo 59, 100 × 100"
    }
}
