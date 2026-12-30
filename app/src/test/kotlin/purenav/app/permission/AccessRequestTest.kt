package purenav.app.permission

import android.Manifest
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AccessRequestTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val answers = mutableListOf<Pair<Boolean, Boolean>>()
    private lateinit var request: AccessRequest

    @Test
    fun anAnswerCarriesTheRationaleFromBeforeAndAfter() {
        show()
        rationale(true)
        compose.runOnUiThread { request.ask() }
        rationale(false)
        answer()
        assertEquals(listOf(true to false), answers)
    }

    @Test
    fun settingsOpenOnThisApp() {
        show()
        compose.runOnUiThread { request.openSettings() }
        val intent = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${compose.activity.packageName}", intent.dataString)
        assertNull(shadowOf(compose.activity).nextStartedActivity)
    }

    private fun show() {
        compose.setContent { request = rememberAccessRequest { before, after -> answers += before to after } }
        compose.waitForIdle()
    }

    private fun rationale(shown: Boolean) {
        shadowOf(compose.activity.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_IMAGES, shown)
    }

    private fun answer() {
        val asked = shadowOf(compose.activity).lastRequestedPermission
        compose.runOnUiThread {
            compose.activity.onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, IntArray(asked.requestedPermissions.size) { -1 })
        }
        compose.waitForIdle()
    }
}
