package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import purenav.core.data.Access
import purenav.core.data.AccessDialog

class FakePermissionStatusTest {
    @Test
    fun startsWithoutAccessByDefault() {
        assertEquals(Access.NeedsPermission, FakePermissionStatus().access.value)
    }

    @Test
    fun setChangesTheCurrentAccess() {
        val status = FakePermissionStatus()
        status.set(Access.Partial)
        assertEquals(Access.Partial, status.access.value)
    }

    @Test
    fun aRefusalMovesTheDialogAndAccessResetsIt() {
        val status = FakePermissionStatus()
        status.onAnswer(rationaleBefore = true, rationaleAfter = false)
        assertEquals(AccessDialog.Blocked, status.dialog.value)
        status.set(Access.Granted)
        assertEquals(AccessDialog.Expected, status.dialog.value)
    }

    @Test
    fun refreshCountsCallsAndKeepsTheValue() {
        val status = FakePermissionStatus(Access.Granted)
        status.refresh()
        status.refresh()
        assertEquals(2, status.refreshCount)
        assertEquals(Access.Granted, status.access.value)
    }
}
