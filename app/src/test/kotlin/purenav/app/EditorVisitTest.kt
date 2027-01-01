package purenav.app

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import purenav.app.di.CopiesModule
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SourceModule
import purenav.app.media.ConsentDialog
import purenav.app.testing.PicturesRule
import purenav.app.testing.inMemoryDatabase
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.PhotoCopies
import purenav.core.db.PureDatabase
import purenav.core.model.EditOperation
import purenav.core.model.MediaWire
import purenav.core.model.QuarterTurn
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakePhotoCopies

@HiltAndroidTest
@UninstallModules(CopiesModule::class, DatabaseModule::class, SourceModule::class, PermissionModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class EditorVisitTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    private val gallery = (1L..9L).map { wire(it, "IMG_$it.jpg") }

    @BindValue
    val source: MediaSource = FakeMediaSource(gallery)

    private var photos = gallery

    private val written = FakePhotoCopies(onDeleted = { id -> galleryBecomes(photos.filter { it.id != id }) }) { id, place ->
        galleryBecomes(photos + wire(id, place.name, width = 175 - id.toInt()))
    }

    @BindValue
    val copies: PhotoCopies = written

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val database: PureDatabase = inMemoryDatabase()

    @Test
    fun undoShowsTheOriginalAndRedoTheCrop() {
        val app = inTheEditor()
        cropAndSave()
        awaitNode("Photo 5, 75 × 100")
        compose.onNodeWithContentDescription("Redo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Undo").performClick()
        awaitNode(VIEWED)
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        app.recreate()
        awaitNode(VIEWED)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Redo").performClick()
        awaitNode("Photo 5, 75 × 100")
        assertEquals(0, written.deleted.size)
    }

    @Test
    fun androidsDialogAsksForAnUndoneEditThatTheAppMayNotDelete() {
        val app = cropAfterAnUndoOfAForeignEdit()
        app.recreate()
        compose.waitForIdle()
        assertNull(shadowOf(app.get()).lastIntentSenderRequest)
        written.refusal = null
        answer(app, question, Activity.RESULT_OK)
        awaitNode("Photo 5, 74 × 100")
        compose.waitForIdle()
        assertEquals(10, photos.size)
        awaitNoDraft()
    }

    @Test
    fun aRefusedDialogStillShowsTheNewCrop() {
        val app = cropAfterAnUndoOfAForeignEdit()
        answer(app, question, Activity.RESULT_CANCELED)
        awaitNode("Photo 5, 74 × 100")
        compose.waitForIdle()
        assertEquals(11, photos.size)
        awaitNoDraft()
        compose.onNodeWithContentDescription("Undo").performClick()
        awaitNode("Photo 5, 75 × 100")
    }

    @Test
    fun anAnswerThatArrivesInANewProcessCounts() {
        val saved = Bundle()
        cropAfterAnUndoOfAForeignEdit().pause().stop().saveInstanceState(saved).destroy()
        val app = Robolectric.buildActivity(MainActivity::class.java, launcher()).create(saved)
        answer(app, question, Activity.RESULT_CANCELED)
        app.start().restoreInstanceState(saved).postCreate(null).resume().visible()
        awaitNode("Photo 5, 74 × 100")
        assertNull(shadowOf(app.get()).lastIntentSenderRequest)
        awaitNoDraft()
    }

    private var question = 0

    private fun cropAfterAnUndoOfAForeignEdit(): ActivityController<MainActivity> {
        val app = inTheEditor()
        cropAndSave()
        awaitNode("Photo 5, 75 × 100")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Undo").performClick()
        awaitNode(VIEWED)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit").performClick()
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        written.refusal = ConsentDialog(PendingIntent.getActivity(app.get(), 0, launcher(), PendingIntent.FLAG_IMMUTABLE).intentSender)
        cropAndSave()
        compose.waitUntil(5_000) {
            compose.waitForIdle()
            shadowOf(app.get()).lastIntentSenderRequest != null
        }
        question = shadowOf(app.get()).lastIntentSenderRequest.requestCode
        return app
    }

    private fun answer(app: ActivityController<MainActivity>, question: Int, result: Int) =
        compose.runOnUiThread { app.get().activityResultRegistry.dispatchResult(question, result, null) }

    @Test
    fun aCropAfterAnUndoReplacesTheUndoneOne() {
        inTheEditor()
        cropAndSave()
        awaitNode("Photo 5, 75 × 100")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Undo").performClick()
        awaitNode(VIEWED)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit").performClick()
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        assertEquals("100 × 100", keptSize())
        cropAndSave()
        awaitNode("Photo 5, 74 × 100")
        compose.waitForIdle()
        assertEquals(listOf("content://media/external/images/media/100"), written.deleted.toList())
        assertEquals(10, photos.size)
        compose.onNodeWithContentDescription("Redo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Undo").performClick()
        awaitNode(VIEWED)
    }

    @Test
    fun aPhotoWithoutEditsHasNothingToUndo() {
        onPhoto5()
        compose.onNodeWithContentDescription("Undo").assertDoesNotExist()
    }

    @Test
    fun saveShowsTheCropOnThePhotoAndInItsCell() {
        val app = inTheEditor()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        cropTheTopLeftCorner()
        compose.onNodeWithText("Save").performClick()
        awaitNode("Photo 5, 75 × 100")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 5 to crop").assertDoesNotExist()
        awaitNoDraft()
        assertEquals("IMG_5_edit1.jpg", written.all.values.single().place.name)
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        awaitNode("Photo 5, 2 versions")
    }

    @Test
    fun aSecondCropStartsFromTheFirst() {
        inTheEditor()
        cropTheTopLeftCorner()
        compose.onNodeWithText("Save").performClick()
        awaitNode("Photo 5, 75 × 100")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit").performClick()
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        assertEquals("75 × 100", keptSize())
        assertEquals("content://media/external/images/media/100", draftOf(5)?.contentUri)
    }

    @Test
    fun cancelDuringASaveLeavesNoCopy() {
        val writing = CompletableDeferred<Unit>()
        written.beforeWriting = { writing.await() }
        inTheEditor()
        cropTheTopLeftCorner()
        compose.onNodeWithText("Save").performClick()
        awaitNode("Saving")
        compose.onNodeWithText("Cancel").performClick()
        assertOnThePhotoWithoutADraft()
        writing.complete(Unit)
        compose.waitForIdle()
        assertEquals(0, written.all.size)
    }

    @Test
    fun aProcessThatEndsWhileWritingStartsOverWithTheSameFrame() {
        written.beforeWriting = { awaitCancellation() }
        val app = inTheEditor()
        cropTheTopLeftCorner()
        val cropped = keptSize()
        compose.onNodeWithText("Save").performClick()
        awaitNode("Saving")
        compose.waitForIdle()
        assertNotNull(draftOf(5)?.copyUri)
        endAndRestart(app)
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        assertEquals(cropped, keptSize())
        assertEquals(0, written.all.size)
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun anUnsavedTurnSurvivesTheEndOfTheProcessAndIsSaved() {
        val app = inTheEditor()
        repeat(2) { compose.onNodeWithContentDescription("Rotate").performClick() }
        awaitNode("Photo 5, rotated by 180°")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Crop frame").assertDoesNotExist()
        endAndRestart(app)
        awaitNode("Photo 5, rotated by 180°")
        compose.waitForIdle()
        compose.onNodeWithText("Save").performClick()
        awaitNode("Photo 5, 75 × 100")
        assertEquals(EditOperation.Rotate(QuarterTurn.UpsideDown), written.all.values.single().operation)
        awaitNoDraft()
    }

    @Test
    fun theEditButtonOpensTheEditorWithTheWholePhoto() {
        inTheEditor()
        compose.onNodeWithContentDescription("Photo 5 to crop").assertIsDisplayed()
        assertEquals("100 × 100", keptSize())
        assertNotNull(draftOf(5))
    }

    @Test
    @Config(sdk = [28])
    fun olderPhonesHaveNoEditButton() {
        onPhoto5()
        compose.onNodeWithContentDescription("Edit").assertDoesNotExist()
    }

    @Test
    fun aVideoHasNoEditButton() {
        onPhoto5()
        galleryBecomes(photos.map { it.copy(lengthMs = 65_000) })
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Video 5, 100 × 100").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Edit").assertDoesNotExist()
    }

    @Test
    fun anUnfinishedCropSurvivesTheEndOfTheProcess() {
        val app = inTheEditor()
        cropTheTopLeftCorner()
        val cropped = keptSize()
        assertEquals(false, cropped == "100 × 100")
        endAndRestart(app)
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        assertEquals(cropped, keptSize())
        compose.onNodeWithText("Cancel").performClick()
        awaitNode(VIEWED)
        awaitNoDraft()
    }

    @Test
    fun cancelReturnsToThePhotoAndDropsTheDraft() {
        inTheEditor()
        cropTheTopLeftCorner()
        compose.onNodeWithText("Cancel").performClick()
        assertOnThePhotoWithoutADraft()
        compose.onNodeWithContentDescription("Edit").performClick()
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        assertEquals("100 × 100", keptSize())
    }

    @Test
    fun backIsCancel() {
        val app = inTheEditor()
        cropTheTopLeftCorner()
        compose.runOnUiThread { app.get().onBackPressedDispatcher.onBackPressed() }
        assertOnThePhotoWithoutADraft()
    }

    @Test
    fun twoQuickTapsOnCancelStayOnThePhoto() {
        inTheEditor()
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.onNodeWithText("Cancel").performClick() }
        compose.mainClock.autoAdvance = true
        assertOnThePhotoWithoutADraft()
    }

    @Test
    fun aLinkLeavesTheEditorAndDropsTheDraft() {
        val app = inTheEditor()
        app.newIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://pureapp.example/photo/2")))
        awaitNode("Photo 2, 100 × 100")
        awaitNoDraft()
    }

    @Test
    fun aFreshStartDropsADraftThatNobodyCanReturnTo() {
        inTheEditor().pause().stop().destroy()
        assertNotNull(draftOf(5))
        Robolectric.buildActivity(MainActivity::class.java, launcher()).setup()
        awaitNode("Photo 5")
        awaitNoDraft()
    }

    private fun galleryBecomes(photos: List<MediaWire>) {
        this.photos = photos
        (source as FakeMediaSource).publish(photos)
    }

    private fun wire(id: Long, name: String, width: Int = 100) =
        MediaWire(id, "content://media/external/images/media/$id", width, 100, 0, id, "image/jpeg", null, name, "DCIM/")

    private fun assertOnThePhotoWithoutADraft() {
        compose.waitForIdle()
        compose.onNodeWithContentDescription(VIEWED).assertIsDisplayed()
        compose.onNodeWithContentDescription("Photo 5 to crop").assertDoesNotExist()
        awaitNoDraft()
    }

    private fun cropAndSave() {
        cropTheTopLeftCorner()
        compose.onNodeWithText("Save").performClick()
    }

    private fun cropTheTopLeftCorner() {
        val photo = compose.onNodeWithContentDescription("Photo 5 to crop").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("Crop frame").performTouchInput {
            down(photo.topLeft)
            repeat(4) { moveBy(Offset(photo.width / 16, photo.height / 16)) }
            up()
        }
        compose.waitForIdle()
    }

    private fun endAndRestart(app: ActivityController<MainActivity>) {
        val saved = Bundle()
        app.pause().stop().saveInstanceState(saved).destroy()
        Robolectric.buildActivity(MainActivity::class.java, launcher()).setup(saved)
    }

    private fun keptSize(): String = compose.onNodeWithContentDescription("Crop frame").fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    private fun inTheEditor(): ActivityController<MainActivity> {
        val app = onPhoto5()
        compose.onNodeWithContentDescription("Edit").performClick()
        awaitNode("Photo 5 to crop")
        compose.waitForIdle()
        return app
    }

    private fun onPhoto5(): ActivityController<MainActivity> {
        val app = Robolectric.buildActivity(MainActivity::class.java, launcher()).setup()
        awaitNode("Photo 5")
        compose.onNodeWithContentDescription("Photo 5").performClick()
        awaitNode(VIEWED)
        compose.waitForIdle()
        return app
    }

    private fun launcher() = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun awaitNoDraft() = compose.waitUntil(5_000) { draftOf(5) == null }

    private fun draftOf(photo: Long) = runBlocking { database.editDraftDao().find(photo) }

    private fun awaitNode(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val VIEWED = "Photo 5, 100 × 100"
    }
}
