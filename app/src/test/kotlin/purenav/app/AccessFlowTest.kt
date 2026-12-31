package purenav.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import purenav.app.di.DatabaseModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.core.data.MediaSource
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao
import purenav.core.model.MediaWire
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakeShownVersionDao

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AccessFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createEmptyComposeRule()

    @BindValue
    val source: MediaSource =
        FakeMediaSource(listOf(MediaWire(7, "content://media/external/images/media/7", 100, 100, 0, 0, "image/jpeg", null)))

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun theGridLeadsToSettingsAndFillsOnTheWayBack() = refusedTwiceThenAllowedInSettings(Intent(app, MainActivity::class.java), "Photo 7")

    @Test
    fun aLinkedPhotoLeadsToSettingsAndAppearsOnTheWayBack() =
        refusedTwiceThenAllowedInSettings(Intent(Intent.ACTION_VIEW, Uri.parse("https://pureapp.example/photo/7"), app, MainActivity::class.java), "Photo 7, 100 × 100")

    @Test
    fun afterARestartThatHidesARefusalTheFirstTapBringsSettings() {
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            await("Allow access")
            compose.onNodeWithText("Open settings").assertDoesNotExist()
            refuse(scenario, rationaleAfter = false)
            await("Open settings")
            refuse(scenario, rationaleAfter = false)
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Allow access")).fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText("Open settings").assertExists()
        }
    }

    private fun refusedTwiceThenAllowedInSettings(intent: Intent, photo: String) {
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            await("Allow access")
            refuse(scenario, rationaleAfter = true)
            compose.onNodeWithText("Open settings").assertDoesNotExist()
            refuse(scenario, rationaleAfter = false)
            await("Open settings")
            compose.onNodeWithText("Allow access").assertDoesNotExist()
            compose.onNodeWithText("Open settings").performClick()
            compose.waitForIdle()
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(app).nextStartedActivity.action)
            scenario.moveToState(Lifecycle.State.STARTED)
            shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES)
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(photo)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    private fun refuse(scenario: ActivityScenario<MainActivity>, rationaleAfter: Boolean) {
        compose.onNodeWithText("Allow access").performClick()
        compose.waitForIdle()
        scenario.onActivity { activity ->
            shadowOf(activity.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_IMAGES, rationaleAfter)
            ReflectionHelpers.setField(Activity::class.java, activity, "mHasCurrentPermissionsRequest", false)
            val asked = shadowOf(activity).lastRequestedPermission
            activity.onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, IntArray(asked.requestedPermissions.size) { -1 })
        }
        compose.waitForIdle()
    }

    private fun await(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }
}
