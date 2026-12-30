package purenav.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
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
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.model.MediaWire
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class, PermissionModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class EditorVisitTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..9L).map { MediaWire(it, "content://media/external/images/media/$it", 100, 100, 0, it, "image/jpeg", null) })

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    private val stored = FakeEditDraftDao()

    @BindValue
    val drafts: EditDraftDao = stored

    @BindValue
    val dao: MediaDao = FakeMediaDao()

    @Test
    fun theEditButtonOpensTheEditorWithTheWholePhoto() {
        inTheEditor()
        compose.onNodeWithContentDescription("Photo 5 to crop").assertIsDisplayed()
        assertEquals("100 × 100", keptSize())
        assertEquals(listOf(5L), stored.rows.map { it.photoId })
    }

    @Test
    @Config(sdk = [28])
    fun olderPhonesHaveNoEditButton() {
        onPhoto5()
        compose.onNodeWithContentDescription("Edit").assertDoesNotExist()
    }

    @Test
    fun anUnfinishedCropSurvivesTheEndOfTheProcess() {
        val app = inTheEditor()
        cropTheTopLeftCorner()
        val cropped = keptSize()
        assertEquals(false, cropped == "100 × 100")
        val saved = Bundle()
        app.pause().stop().saveInstanceState(saved).destroy()
        Robolectric.buildActivity(MainActivity::class.java, launcher()).setup(saved)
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
        assertEquals(1, stored.rows.size)
        Robolectric.buildActivity(MainActivity::class.java, launcher()).setup()
        awaitNode("Photo 5")
        awaitNoDraft()
    }

    private fun assertOnThePhotoWithoutADraft() {
        compose.waitForIdle()
        compose.onNodeWithContentDescription(VIEWED).assertIsDisplayed()
        compose.onNodeWithContentDescription("Photo 5 to crop").assertDoesNotExist()
        awaitNoDraft()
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

    private fun awaitNoDraft() = compose.waitUntil(5_000) { stored.rows.isEmpty() }

    private fun awaitNode(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val VIEWED = "Photo 5, 100 × 100"
    }
}
