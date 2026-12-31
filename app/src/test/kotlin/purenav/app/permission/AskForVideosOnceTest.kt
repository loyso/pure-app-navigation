package purenav.app.permission

import android.Manifest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import purenav.core.data.Access

@RunWith(RobolectricTestRunner::class)
class AskForVideosOnceTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private var access by mutableStateOf(Access.Granted)
    private var asked = 0

    @Test
    fun someoneWhoAllowedOnlyPhotosIsAskedOnce() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES)
        show()
        access = Access.Partial
        compose.waitForIdle()
        access = Access.Granted
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun someoneWhoAllowedBothIsNotAsked() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        show()
        assertEquals(0, asked)
    }

    @Test
    fun someoneWhoAllowedNothingIsNotAsked() {
        access = Access.NeedsPermission
        show()
        assertEquals(0, asked)
    }

    private fun show() {
        compose.setContent { AskForVideosOnce(access) { asked++ } }
        compose.waitForIdle()
    }
}
