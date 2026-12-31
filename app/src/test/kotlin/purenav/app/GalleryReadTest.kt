package purenav.app

import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.SQLException
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.media.FakeGalleryProvider
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.data.PermissionStatus
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow
import purenav.core.db.ShownVersionDao
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, PermissionModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class GalleryReadTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    private val storage = FakeMediaDao()

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = storage

    @Test
    fun aRefusedReadKeepsTheStoredPhotosAndTheNextChangeIsRead() {
        val gallery = Robolectric.buildContentProvider(FakeGalleryProvider::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
            .get()
        gallery.failure = { throw SecurityException() }
        runBlocking { dao.replaceSnapshot(listOf(row(5))) }
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitPhoto("Photo 5")
            gallery.failure = null
            gallery.rows += mapOf(MediaStore.Images.Media._ID to 7L)
            RuntimeEnvironment.getApplication().contentResolver.notifyChange(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null)
            awaitPhoto("Photo 7")
            compose.onNodeWithContentDescription("Photo 5").assertDoesNotExist()
        }
    }

    @Test
    fun aRefusedFirstReadSaysSoAndTryingAgainShowsThePhotos() {
        val gallery = Robolectric.buildContentProvider(FakeGalleryProvider::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
            .get()
        gallery.failure = { throw SecurityException() }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Couldn't read your gallery")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("No photos yet").assertDoesNotExist()
            gallery.failure = null
            gallery.rows += mapOf(MediaStore.Images.Media._ID to 7L)
            compose.onNodeWithText("Try again").performClick()
            awaitPhoto("Photo 7")
        }
    }

    @Test
    fun aFullStorageOnTheFirstStartSaysSoAndTryingAgainShowsThePhotos() {
        val gallery = Robolectric.buildContentProvider(FakeGalleryProvider::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
            .get()
        gallery.rows += mapOf(MediaStore.Images.Media._ID to 7L)
        storage.readFailure = SQLException()
        storage.storeFailure = SQLException()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Couldn't save your list of photos. Your storage may be full")).fetchSemanticsNodes().isNotEmpty() }
            storage.readFailure = null
            storage.storeFailure = null
            compose.onNodeWithText("Try again").performClick()
            awaitPhoto("Photo 7")
        }
    }

    @Test
    fun aLinkedPhotoSaysThatTheReadFailedAndTryingAgainShowsIt() {
        val gallery = Robolectric.buildContentProvider(FakeGalleryProvider::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
            .get()
        gallery.failure = { throw SecurityException() }
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("https://pureapp.example/photo/7"), RuntimeEnvironment.getApplication(), MainActivity::class.java)
        ActivityScenario.launch<MainActivity>(link).use {
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Couldn't read your gallery")).fetchSemanticsNodes().isNotEmpty() }
            gallery.failure = null
            gallery.rows += mapOf(MediaStore.Images.Media._ID to 7L, MediaStore.Images.Media.WIDTH to 100, MediaStore.Images.Media.HEIGHT to 100)
            compose.onNodeWithText("Try again").performClick()
            awaitPhoto("Photo 7, 100 × 100")
        }
    }

    private fun awaitPhoto(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun row(id: Long) = MediaRow(id, "content://media/external/images/media/$id", 100, 100, 0, 0, "image/jpeg", null)
}
