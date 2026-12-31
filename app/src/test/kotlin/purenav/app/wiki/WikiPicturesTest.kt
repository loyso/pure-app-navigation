package purenav.app.wiki

import androidx.compose.material3.MotionScheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.DurationUnit
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.app.MainActivity
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.app.testing.capturePixels
import purenav.app.transition.flightTime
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
import purenav.core.model.ThumbnailSize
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h640dp-xhdpi")
class WikiPicturesTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule().apply { painted = { paintedPhoto(it, watched = WATCHED) } }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..PHOTOS).map(::wire))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val sizes: ThumbnailSizeSetting = FakeThumbnailSizeSetting()

    @BindValue
    val theme: ThemeSetting = FakeThemeSetting()

    @BindValue
    val language: LanguageSetting = FakeLanguageSetting()

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    private val flightTime = MotionScheme.expressive().flightTime()

    @Test
    fun thumbnailSizes() {
        await("Photo $PHOTOS")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(FIRST_ON_SCREEN)
        val heights = mutableListOf<Float>()
        val frames = listOf(ThumbnailSize.Small, ThumbnailSize.Medium, ThumbnailSize.Large, ThumbnailSize.Small).map { size ->
            runBlocking { sizes.choose(size) }
            compose.waitForIdle()
            heights += compose.onNodeWithContentDescription("Photo $WATCHED").fetchSemanticsNode().boundsInRoot.center.y
            frame(size.name)
        }
        heights.forEach { assertEquals(heights.first(), it, ONE_PIXEL, "the watched photo moved: $heights") }
        listOf(Strip("Changing the thumbnail size", frames)).saveTo("thumbnail-sizes")
    }

    @Test
    fun changingTheSize() {
        await("Photo $PHOTOS")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(FIRST_ON_SCREEN)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        listOf(ThumbnailSize.Medium, ThumbnailSize.Large, ThumbnailSize.Small).map { size ->
            runBlocking { sizes.choose(size) }
            film("To ${size.name.lowercase()}").also { rest() }
        }.saveTo("changing-the-size")
    }

    @Test
    fun openingAndGoingBack() {
        await("Photo $PHOTOS")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(FIRST_ON_SCREEN)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Photo $WATCHED").performClick()
        val opening = film("Opening")
        assertEquals(screenWidth(), widthOfOpenPhoto(), ONE_PIXEL)
        rest()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        val goingBack = film("Going back")
        listOf(opening, goingBack).saveTo("opening-and-going-back")
    }

    @Test
    fun landingAfterManySwipes() {
        await("Photo $PHOTOS")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.waitForIdle()
        val frames = mutableListOf(frame("The grid"))
        compose.onNodeWithContentDescription("Photo $TAPPED").performClick()
        compose.waitForIdle()
        frames += frame("Photo $TAPPED is open")
        repeat((TAPPED - WATCHED).toInt()) {
            compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        frames += frame("${TAPPED - WATCHED} swipes later")
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        advanceBy(UNDERWAY_PERCENT)
        frames += frame("On the way back")
        rest()
        compose.onNodeWithContentDescription("Photo $WATCHED").assertIsDisplayed()
        frames += frame("Landed")
        listOf(Strip("Back lands on the photo you ended on", frames)).saveTo("landing-after-swipes")
    }

    private fun film(title: String): Strip {
        compose.waitForIdle()
        repeat(FRAMES_BEFORE_TAKE_OFF) { compose.mainClock.advanceTimeByFrame() }
        var shown = 0
        return Strip("$title", PERCENT_OF_THE_FLIGHT.map { percent ->
            advanceBy(percent - shown)
            shown = percent
            frame("%.2f s".format(Locale.ROOT, (flightTime * percent / 100).toDouble(DurationUnit.SECONDS)))
        })
    }

    private fun advanceBy(percent: Int) {
        compose.mainClock.advanceTimeBy((flightTime * percent / 100).inWholeMilliseconds)
        compose.waitForIdle()
    }

    private fun rest() {
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun frame(label: String) = Frame(label, compose.onRoot().capturePixels("wiki_frame"))

    private fun screenWidth() = compose.onRoot().fetchSemanticsNode().size.width.toFloat()

    private fun widthOfOpenPhoto() = compose.onNodeWithContentDescription("Photo $WATCHED, $PAINTED_WIDTH × $PAINTED_HEIGHT").fetchSemanticsNode().boundsInRoot.width

    private fun List<Strip>.saveTo(name: String) = saveTo(File("$PICTURES/$name.png"))

    private fun await(description: String) {
        compose.waitUntil(PATIENCE_MS) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun wire(id: Long) = MediaWire(id, "content://media/external/images/media/$id", PAINTED_WIDTH, PAINTED_HEIGHT, 0, id, "image/jpeg", null)

    private companion object {
        val PERCENT_OF_THE_FLIGHT = listOf(5, 25, 45, 65, 85, 100)
        const val PICTURES = "../docs/wiki/pictures"
        const val PHOTOS = 100L
        const val WATCHED = 42L
        const val FIRST_ON_SCREEN = 44
        const val TAPPED = 90L
        const val FRAMES_BEFORE_TAKE_OFF = 2
        const val UNDERWAY_PERCENT = 40
        const val ONE_PIXEL = 1f
        const val PATIENCE_MS = 5_000L
    }
}
