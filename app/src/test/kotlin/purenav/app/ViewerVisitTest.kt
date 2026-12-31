package purenav.app

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import purenav.app.di.DaoModule
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SettingsModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.app.testing.inMemoryDatabase
import purenav.core.data.Access
import purenav.core.data.LanguageSetting
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.ThemeSetting
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow
import purenav.core.db.PureDatabase
import purenav.core.db.ShownVersionDao
import purenav.core.db.StackRow
import purenav.core.model.MediaWire
import purenav.core.model.ThumbnailSize
import purenav.core.testing.FakeLanguageSetting
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeThemeSetting
import purenav.core.testing.FakeThumbnailSizeSetting

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, DaoModule::class, SourceModule::class, PermissionModule::class, SettingsModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class ViewerVisitTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..60L).map(::wire))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val sizes: ThumbnailSizeSetting = FakeThumbnailSizeSetting()

    @BindValue
    val theme: ThemeSetting = FakeThemeSetting()

    @BindValue
    val language: LanguageSetting = FakeLanguageSetting()

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    private val watched = WatchedDao(database.mediaDao())

    @BindValue
    val shownVersions: ShownVersionDao = database.shownVersionDao()

    @BindValue
    val drafts: EditDraftDao = database.editDraftDao()

    @BindValue
    val dao: MediaDao = watched

    @Test
    fun aLinkToAnotherPhotoSwapsThePageWithoutAFade() {
        val app = onPhoto(59)
        compose.mainClock.autoAdvance = false
        app.newIntent(link(50))
        repeat(FRAMES_TO_SWAP) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithContentDescription("Photo 59, 100 × 100").assertDoesNotExist()
    }

    @Test
    fun eachPhotoOfAVisitGetsAViewModelOfItsOwn() {
        val app = onPhoto(59)
        app.newIntent(link(50))
        awaitPhoto("Photo 50, 100 × 100")
        compose.waitForIdle()
        assertEquals(setOf(58L, 59L, 60L, 49L, 50L, 51L), watched.opened.toSet())
        assertEquals(6, watched.opened.size)
        assertEquals(setOf(49L, 50L, 51L), watched.active)
    }

    @Test
    fun aRebuiltActivityKeepsThePhotosViewModel() {
        val app = onPhoto(59)
        app.recreate()
        awaitPhoto("Photo 59, 100 × 100")
        assertEquals(3, watched.opened.size)
    }

    @Test
    fun goingBackEndsTheVisit() {
        val app = onPhoto(59)
        app.get().onBackPressedDispatcher.onBackPressed()
        awaitPhoto("Photo 60")
        compose.waitForIdle()
        assertEquals(emptySet(), watched.active)
    }

    @Test
    fun aTapDuringTheFadeBackOpensTheTappedPhoto() {
        val app = onPhoto(59)
        compose.mainClock.autoAdvance = false
        app.get().onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        repeat(FRAMES_INTO_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithContentDescription("Photo 59, 100 × 100").assertExists()
        compose.onNodeWithContentDescription("Photo 57").performClick()
        compose.mainClock.autoAdvance = true
        awaitPhoto("Photo 57, 100 × 100")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 59, 100 × 100").assertDoesNotExist()
        assertEquals(setOf(56L, 57L, 58L), watched.active)
    }

    @Test
    fun aTouchIsNeverLostWhileThePhotoFliesBack() {
        val app = onPhoto(59)
        for (frames in listOf(2, 8, 13, 17)) {
            compose.mainClock.autoAdvance = false
            app.get().onBackPressedDispatcher.onBackPressed()
            compose.waitForIdle()
            repeat(frames) { compose.mainClock.advanceTimeByFrame() }
            compose.onNodeWithContentDescription("Photo 59, 100 × 100").assertExists()
            compose.onNodeWithContentDescription("Photo 59").performClick()
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            assertShown("Photo 59, 100 × 100")
        }
    }

    @Test
    fun goingBackFromALinkedPhotoFarDownLandsOnItsCell() {
        val app = onPhoto(59)
        app.newIntent(link(20))
        awaitPhoto("Photo 20, 100 × 100")
        compose.waitForIdle()
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 20")
    }

    @Test
    fun aColdStartByLinkFliesToItsCellToo() {
        val app = Robolectric.buildActivity(MainActivity::class.java, link(20)).setup()
        awaitPhoto("Photo 20, 100 × 100")
        compose.waitForIdle()
        val before = widthOf("Photo 20, 100 × 100")
        compose.mainClock.autoAdvance = false
        app.get().onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        repeat(FRAMES_INTO_THE_FADE) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        assertNotEquals(before, widthOf("Photo 20, 100 × 100"))
        compose.mainClock.autoAdvance = true
        awaitPhoto("Photo 20")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 20").assertIsDisplayed()
        compose.onNodeWithContentDescription("Photo 60").assertDoesNotExist()
    }

    @Test
    fun aPhotoWhoseCellIsOnScreenLeavesTheGridAlone() {
        val app = onPhoto(59)
        app.newIntent(link(55))
        awaitPhoto("Photo 55, 100 × 100")
        compose.waitForIdle()
        app.get().onBackPressedDispatcher.onBackPressed()
        awaitPhoto("Photo 60")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 60").assertIsDisplayed()
    }

    @Test
    fun aPhotoAddedDuringTheVisitDoesNotMoveTheLanding() {
        val app = onPhoto(59)
        app.newIntent(link(20))
        awaitPhoto("Photo 20, 100 × 100")
        galleryBecomes(1L..90L)
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 20")
    }

    @Test
    fun aSwipeShowsTheNextPhotoAndBackLandsOnItsCell() {
        val app = onPhoto(59)
        swipeToNext()
        assertShown("Photo 58, 100 × 100")
        assertEquals(setOf(57L, 58L, 59L), watched.active)
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 58")
    }

    @Test
    @Config(qualifiers = "+iw")
    fun fromRightToLeftTheNextPhotoComesFromTheLeft() {
        val app = onPhoto(59)
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertShown("Photo 58, 100 × 100")
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 58")
    }

    @Test
    fun swipingFarFromSmallThumbnailsLandsOnTheCell() = swipesFarAndLands(ThumbnailSize.Small)

    @Test
    fun swipingFarFromMediumThumbnailsLandsOnTheCell() = swipesFarAndLands(ThumbnailSize.Medium)

    @Test
    fun swipingFarFromLargeThumbnailsLandsOnTheCell() = swipesFarAndLands(ThumbnailSize.Large)

    private fun swipesFarAndLands(size: ThumbnailSize) {
        runBlocking { sizes.choose(size) }
        val app = onPhoto(60)
        repeat(30) { swipeToNext() }
        assertShown("Photo 30, 100 × 100")
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 30")
        val columns = compose.onRoot().fetchSemanticsNode().boundsInRoot.width / widthOf("Photo 30")
        assertEquals(COLUMNS.getValue(size), columns.toInt())
    }

    @Test
    fun aSwipeWhileThePhotoIsStillFlyingChangesNothing() {
        startOnTheGrid()
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot.width
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Photo 59").performClick()
        advanceUntil { isShowing("Photo 59, 100 × 100") && widthOf("Photo 59, 100 × 100") > screen * 0.95f }
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.mainClock.autoAdvance = true
        assertShown("Photo 59, 100 × 100")
        swipeToNext()
        assertShown("Photo 58, 100 × 100")
    }

    @Test
    fun backWorksWhileThePhotoIsStillFlying() {
        val app = startOnTheGrid()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Photo 59").performClick()
        advanceUntil { isShowing("Photo 59, 100 × 100") }
        repeat(FRAMES_INTO_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        app.get().onBackPressedDispatcher.onBackPressed()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 59, 100 × 100").assertDoesNotExist()
        compose.onNodeWithContentDescription("Photo 59").assertIsDisplayed()
    }

    private fun startOnTheGrid(): ActivityController<MainActivity> {
        val app = Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        awaitPhoto("Photo 59")
        compose.waitForIdle()
        return app
    }

    private fun advanceUntil(reached: () -> Boolean) {
        repeat(1_000) {
            if (reached()) return
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        error("never reached")
    }

    private fun isShowing(description: String) = compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun manySwipesAreStillOneStepBack() {
        val app = onPhoto(59)
        repeat(30) { swipeToNext() }
        assertShown("Photo 29, 100 × 100")
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 29")
    }

    @Test
    fun onlyTheNearestNeighboursAreReadyBeforeTheFingerMoves() {
        onPhoto(50)
        assertAsked(49L..51L)
        swipeToNext()
        assertAsked(48L..51L)
    }

    @Test
    fun theNeighboursWaitUntilThePhotoHasArrived() {
        Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        awaitPhoto("Photo 50")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Photo 50").performClick()
        compose.waitForIdle()
        repeat(FRAMES_INTO_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(setOf(50L), watched.active)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(setOf(49L, 50L, 51L), watched.active)
    }

    @Test
    fun aScreenReaderStepsThroughThePhotosWithoutSwiping() {
        val app = onPhoto(59)
        assertSteps(hasContentDescription("Photo 59, 100 × 100"), "2 of 60", "Next photo", "Previous photo")
        step(hasContentDescription("Photo 59, 100 × 100"), "Next photo")
        assertShown("Photo 58, 100 × 100")
        step(hasContentDescription("Photo 58, 100 × 100"), "Previous photo")
        assertShown("Photo 59, 100 × 100")
        app.get().onBackPressedDispatcher.onBackPressed()
        assertLandsWithoutMoving("Photo 59")
    }

    @Test
    fun theFirstAndTheLastPhotoOfferOneStep() {
        val app = onPhoto(60)
        assertSteps(hasContentDescription("Photo 60, 100 × 100"), "1 of 60", "Next photo")
        app.newIntent(link(1))
        awaitPhoto("Photo 1, 100 × 100")
        compose.waitForIdle()
        assertSteps(hasContentDescription("Photo 1, 100 × 100"), "60 of 60", "Previous photo")
    }

    @Test
    fun aDamagedPhotoDoesNotTrapAScreenReader() {
        pictures.damaged = setOf(58)
        onPhoto(59)
        step(hasContentDescription("Photo 59, 100 × 100"), "Next photo")
        val message = hasText("Couldn't open this photo")
        compose.waitUntil(5_000) { compose.onAllNodes(message).fetchSemanticsNodes().isNotEmpty() }
        assertSteps(message, "3 of 60", "Next photo", "Previous photo")
        step(message, "Next photo")
        assertShown("Photo 57, 100 × 100")
    }

    @Test
    fun theFirstPhotoHasNothingBeforeIt() {
        onPhoto(60)
        swipeToPrevious()
        assertShown("Photo 60, 100 × 100")
    }

    @Test
    fun backInTheMiddleOfASwipeFliesThePhotoTheVisitIsOn() {
        val app = onPhoto(59)
        dragMostOfTheWayToNext()
        val before = widthOf("Photo 58, 100 × 100")
        compose.mainClock.autoAdvance = false
        app.get().onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        repeat(FRAMES_INTO_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(before, widthOf("Photo 58, 100 × 100"))
        assertNotEquals(before, widthOf("Photo 59, 100 × 100"))
        assertLandsWithoutMoving("Photo 59")
        compose.onNodeWithContentDescription("Photo 60").assertIsDisplayed()
    }

    @Test
    fun aRebuiltActivityStaysOnTheSwipedPhoto() {
        val app = onPhoto(59)
        swipeToNext()
        app.recreate()
        awaitPhoto("Photo 58, 100 × 100")
        assertShown("Photo 58, 100 × 100")
        assertEquals(setOf(60L, 59L, 58L, 57L), watched.opened.toSet())
        assertEquals(4, watched.opened.size)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun nightfallKeepsTheSwipedPhotoOpen() {
        val app = onPhoto(59)
        swipeToNext()
        RuntimeEnvironment.setQualifiers("+night")
        app.recreate()
        assertTrue(app.get().resources.configuration.isNightModeActive)
        awaitPhoto("Photo 58, 100 × 100")
        assertShown("Photo 58, 100 × 100")
        assertEquals(4, watched.opened.size)
    }

    @Test
    fun aLinkWinsOverAFingerThatIsStillDown() {
        val app = onPhoto(59)
        dragMostOfTheWayToNext()
        app.newIntent(link(20))
        awaitPhoto("Photo 20, 100 × 100")
        compose.onRoot().performTouchInput { up() }
        assertShown("Photo 20, 100 × 100")
    }

    @Test
    fun aSwipeGoesPastADamagedPhoto() {
        pictures.damaged = setOf(58)
        onPhoto(59)
        swipeToNext()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Couldn't open this photo")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Couldn't open this photo").assertIsDisplayed()
        swipeToNext()
        assertShown("Photo 57, 100 × 100")
    }

    @Test
    fun aPhotoDeletedWhileOpenKeepsItsPlaceBetweenItsNeighbours() {
        onPhoto(59)
        swipeToNext()
        galleryBecomes((1L..60L) - 58L)
        compose.onNodeWithText("This photo is no longer in your gallery").assertIsDisplayed()
        swipeToNext()
        assertShown("Photo 57, 100 × 100")
    }

    @Test
    fun aGalleryThatChangesDuringASwipeReturnsToThePhotoOfTheVisit() {
        onPhoto(59)
        dragMostOfTheWayToNext()
        galleryBecomes(1L..63L)
        compose.onRoot().performTouchInput { up() }
        assertShown("Photo 59, 100 × 100")
        swipeToNext()
        assertShown("Photo 58, 100 × 100")
    }

    @Test
    fun aPhotoAndItsEditsAreOnePageAndOneCell() {
        val app = onPhoto(59)
        val edited = wire(59).copy(displayName = "IMG_59.jpg", folder = "DCIM/Camera/")
        val edit = wire(61).copy(displayName = "IMG_59_edit1.jpg", folder = "DCIM/Camera/", width = 200)
        galleryBecomes((1L..60L).map { if (it == 59L) edited else wire(it) } + edit)
        assertShown("Photo 59, 200 × 100")
        compose.waitUntil(5_000) { 61L in pictures.askedByViewer }
        swipeToNext()
        assertShown("Photo 58, 100 × 100")
        swipeToPrevious()
        assertShown("Photo 59, 200 × 100")
        app.get().onBackPressedDispatcher.onBackPressed()
        awaitPhoto("Photo 59, 2 versions")
        compose.onNodeWithContentDescription("Photo 61").assertDoesNotExist()
    }

    @Test
    fun aLinkIntoALongGalleryStaysOnItsPhoto() {
        (source as FakeMediaSource).publish((1L..3_000L).map(::wire))
        Robolectric.buildActivity(MainActivity::class.java, link(20)).setup()
        awaitPhoto("Photo 20, 100 × 100")
        assertShown("Photo 20, 100 × 100")
        swipeToNext()
        assertShown("Photo 19, 100 × 100")
    }

    private fun assertSteps(photo: SemanticsMatcher, position: String, vararg labels: String) {
        val config = compose.onNode(photo).fetchSemanticsNode().config
        assertEquals(position, config[SemanticsProperties.StateDescription])
        assertEquals(labels.toList(), config[SemanticsActions.CustomActions].map { it.label })
    }

    private fun step(photo: SemanticsMatcher, label: String) {
        val action = compose.onNode(photo).fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

    private fun assertAsked(ids: LongRange) {
        compose.waitUntil(5_000) { pictures.askedByViewer.containsAll(ids.toList()) }
        compose.waitForIdle()
        assertEquals(ids.toSet(), pictures.askedByViewer.toSet())
    }

    private fun galleryBecomes(ids: Iterable<Long>) = galleryBecomes(ids.map(::wire))

    private fun galleryBecomes(photos: List<MediaWire>) {
        val before = watched.replaced
        (source as FakeMediaSource).publish(photos)
        compose.waitUntil(5_000) { compose.waitForIdle(); watched.replaced > before }
        compose.waitForIdle()
    }

    private fun dragMostOfTheWayToNext() {
        compose.onRoot().performTouchInput {
            down(centerRight)
            repeat(7) { moveBy(Offset(-width / 10f, 0f)) }
        }
    }

    private fun widthOf(description: String): Int =
        compose.onNodeWithContentDescription(description).fetchSemanticsNode().size.width

    private fun swipeToNext() {
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
    }

    private fun swipeToPrevious() {
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
    }

    private fun assertShown(description: String) {
        compose.waitForIdle()
        val bounds = compose.onNodeWithContentDescription(description).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(screen.center.x, bounds.center.x, 1f)
    }

    private fun assertLandsWithoutMoving(cell: String) {
        compose.mainClock.autoAdvance = false
        val tops = List(30) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasContentDescription(cell)).fetchSemanticsNodes().map { it.boundsInRoot.top }
        }.flatten()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription(cell).assertIsDisplayed()
        assertEquals(1, tops.toSet().size, "tops $tops")
    }

    private fun onPhoto(id: Long): ActivityController<MainActivity> {
        val app = Robolectric.buildActivity(MainActivity::class.java, Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)).setup()
        awaitPhoto("Photo $id")
        compose.onNodeWithContentDescription("Photo $id").performClick()
        awaitPhoto("Photo $id, 100 × 100")
        compose.waitForIdle()
        return app
    }

    private fun link(id: Long): Intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pureapp.example/photo/$id"))
        .setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun awaitPhoto(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun wire(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, id, "image/jpeg", null)

    private class WatchedDao(private val dao: MediaDao) : MediaDao by dao {
        val opened = mutableListOf<Long>()
        val active = mutableSetOf<Long>()

        @Volatile
        var replaced = 0
            private set

        override suspend fun replaceSnapshot(rows: List<MediaRow>) {
            dao.replaceSnapshot(rows)
            replaced++
        }

        override fun observe(id: Long): Flow<StackRow?> {
            opened += id
            return dao.observe(id).onStart { active += id }.onCompletion { active -= id }
        }
    }

    private companion object {
        const val FRAMES_TO_SWAP = 4
        const val FRAMES_INTO_THE_FADE = 10
        val COLUMNS = mapOf(ThumbnailSize.Small to 3, ThumbnailSize.Medium to 2, ThumbnailSize.Large to 1)
    }
}
