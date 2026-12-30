package purenav.app.permission

import android.Manifest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import purenav.core.data.Access
import purenav.core.data.AccessDialog

@RunWith(RobolectricTestRunner::class)
class AndroidPermissionStatusTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun nothingGrantedNeedsPermission() {
        assertEquals(Access.NeedsPermission, AndroidPermissionStatus(app).access.value)
    }

    @Test
    fun allPhotosGrantedIsGranted() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertEquals(Access.Granted, AndroidPermissionStatus(app).access.value)
    }

    @Test
    fun selectedPhotosOnlyIsPartial() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertEquals(Access.Partial, AndroidPermissionStatus(app).access.value)
    }

    @Test
    fun refreshPicksUpAGrantMadeLater() {
        val status = AndroidPermissionStatus(app)
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES)
        assertEquals(Access.NeedsPermission, status.access.value)
        status.refresh()
        assertEquals(Access.Granted, status.access.value)
    }

    @Test
    fun aBlockedDialogIsForgottenOnceAccessIsGranted() {
        val status = AndroidPermissionStatus(app)
        status.onAnswer(rationaleBefore = true, rationaleAfter = false)
        assertEquals(AccessDialog.Blocked, status.dialog.value)
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES)
        status.refresh()
        assertEquals(AccessDialog.Expected, status.dialog.value)
    }

    @Test
    fun anAnswerThatGrantsAccessIsNotARefusal() {
        val status = AndroidPermissionStatus(app)
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        status.onAnswer(rationaleBefore = false, rationaleAfter = false)
        assertEquals(Access.Partial, status.access.value)
        assertEquals(AccessDialog.Expected, status.dialog.value)
    }

    @Test
    fun refreshPicksUpARevokeMadeLater() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES)
        val status = AndroidPermissionStatus(app)
        shadowOf(app).denyPermissions(Manifest.permission.READ_MEDIA_IMAGES)
        status.refresh()
        assertEquals(Access.NeedsPermission, status.access.value)
    }
}
