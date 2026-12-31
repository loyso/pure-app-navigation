package purenav.app

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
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
import purenav.core.db.ShownVersionDao
import purenav.core.db.toRow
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
class DeepLinkTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..3L).map(::wire))

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    @Test
    fun aLinkOpensThatPhotoOverTheGrid() {
        launch("https://pureapp.example/photo/2").use { scenario ->
            awaitPhoto("Photo 2, 100 × 100")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            awaitPhoto("Photo 3")
            compose.onNodeWithContentDescription("Photo 2, 100 × 100").assertDoesNotExist()
        }
    }

    @Test
    fun aLinkBeforeGalleryAccessAsksForItThenShowsThePhoto() {
        val access = permissions as FakePermissionStatus
        access.set(Access.NeedsPermission)
        launch("https://pureapp.example/photo/2").use {
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Allow access to show this photo").fetchSemanticsNodes().isNotEmpty() }
            access.set(Access.Granted)
            awaitPhoto("Photo 2, 100 × 100")
        }
    }

    @Test
    fun aStoredPhotoWithoutGalleryAccessAsksForItThenIsShown() {
        val access = permissions as FakePermissionStatus
        access.set(Access.NeedsPermission)
        runBlocking { dao.replaceSnapshot(listOf(wire(2).toRow())) }
        launch("https://pureapp.example/photo/2").use {
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Allow access to show this photo").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Photo 2, 100 × 100").assertDoesNotExist()
            access.set(Access.Granted)
            awaitPhoto("Photo 2, 100 × 100")
        }
    }

    @Test
    fun aPhotoOutsideThePickedOnesAppearsOnceItIsPicked() {
        (permissions as FakePermissionStatus).set(Access.Partial)
        (source as FakeMediaSource).publish(listOf(wire(1)))
        launch("https://pureapp.example/photo/2").use {
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Pick more").fetchSemanticsNodes().isNotEmpty() }
            (source as FakeMediaSource).publish(listOf(wire(1), wire(2)))
            awaitPhoto("Photo 2, 100 × 100")
        }
    }

    @Test
    fun aDamagedPictureSaysSoAndIsStillInTheGrid() {
        pictures.damaged = setOf(2)
        launch("https://pureapp.example/photo/2").use { scenario ->
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Couldn't open this photo").fetchSemanticsNodes().isNotEmpty() }
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            awaitPhoto("Photo 2")
        }
    }

    @Test
    fun theTestSchemeWorksToo() {
        launch("pureapp-test://photo/1").use { awaitPhoto("Photo 1, 100 × 100") }
    }

    @Test
    fun aLinkOpensAboutOverTheGrid() {
        launch("https://pureapp.example/about").use { scenario ->
            awaitText("Version ${BuildConfig.VERSION_NAME}")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            awaitPhoto("Photo 3")
        }
    }

    @Test
    fun savedStateWinsOverTheLaunchLink() {
        launch("https://pureapp.example/photo/2").use { scenario ->
            awaitPhoto("Photo 2, 100 × 100")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            awaitPhoto("Photo 3")
            scenario.recreate()
            awaitPhoto("Photo 3")
            compose.onNodeWithContentDescription("Photo 2, 100 × 100").assertDoesNotExist()
        }
    }

    @Test
    fun aLinkTheAppCannotReadOpensTheGrid() {
        launch("https://pureapp.example/album/2").use { awaitPhoto("Photo 3") }
    }

    @Test
    fun aLinkWhileRunningOpensThatPhotoOverTheGrid() {
        val app = running(plain())
        awaitPhoto("Photo 3")
        app.newIntent(link("https://pureapp.example/photo/2"))
        awaitPhoto("Photo 2, 100 × 100")
        back(app)
        awaitPhoto("Photo 3")
        back(app)
        assertTrue(app.get().isFinishing)
    }

    @Test
    fun aTestLinkWhileRunningWorksToo() {
        val app = running(plain())
        awaitPhoto("Photo 3")
        app.newIntent(link("pureapp-test://photo/2"))
        awaitPhoto("Photo 2, 100 × 100")
    }

    @Test
    fun aLinkWhileOnAPhotoReplacesTheStackInsteadOfStacking() {
        val app = running(link("https://pureapp.example/photo/1"))
        awaitPhoto("Photo 1, 100 × 100")
        app.newIntent(link("https://pureapp.example/photo/3"))
        awaitPhoto("Photo 3, 100 × 100")
        back(app)
        awaitPhoto("Photo 2")
        compose.onNodeWithContentDescription("Photo 1, 100 × 100").assertDoesNotExist()
    }

    @Test
    fun aRunningLinkIsAppliedOnceNotAgainOnRecreate() {
        val app = running(plain())
        awaitPhoto("Photo 3")
        app.newIntent(link("https://pureapp.example/photo/2"))
        awaitPhoto("Photo 2, 100 × 100")
        back(app)
        awaitPhoto("Photo 3")
        app.recreate()
        awaitPhoto("Photo 3")
        compose.onNodeWithContentDescription("Photo 2, 100 × 100").assertDoesNotExist()
    }

    @Test
    fun aRunningLinkTheAppCannotReadChangesNothing() {
        val app = running(link("https://pureapp.example/photo/1"))
        awaitPhoto("Photo 1, 100 × 100")
        app.newIntent(link("https://pureapp.example/album/9"))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo 1, 100 × 100").assertExists()
    }

    private fun running(intent: Intent): ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java, intent).setup()

    private fun back(app: ActivityController<MainActivity>) {
        app.get().onBackPressedDispatcher.onBackPressed()
    }

    private fun plain(): Intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun launch(url: String): ActivityScenario<MainActivity> = ActivityScenario.launch(link(url))

    private fun link(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun awaitPhoto(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun wire(id: Long) = MediaWire(id, "content://media/external/images/media/$id", 100, 100, 0, id, "image/jpeg", null)
}
