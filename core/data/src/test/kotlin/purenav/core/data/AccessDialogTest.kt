package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals

class AccessDialogTest {
    @Test
    fun aFirstRefusalLeavesTheDialog() {
        assertEquals(AccessDialog.Expected, AccessDialog.Expected.afterRefusal(rationaleBefore = false, rationaleAfter = true))
    }

    @Test
    fun aSecondRefusalBlocksTheDialog() {
        assertEquals(AccessDialog.Blocked, AccessDialog.Expected.afterRefusal(rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun aDialogClosedWithoutAnAnswerIsNotARefusal() {
        assertEquals(AccessDialog.Doubtful, AccessDialog.Expected.afterRefusal(rationaleBefore = false, rationaleAfter = false))
        assertEquals(AccessDialog.Expected, AccessDialog.Expected.afterRefusal(rationaleBefore = true, rationaleAfter = true))
    }

    @Test
    fun askingAgainWithoutAnyAnswerEndsInSettings() {
        assertEquals(AccessDialog.Blocked, AccessDialog.Doubtful.afterRefusal(rationaleBefore = false, rationaleAfter = false))
    }

    @Test
    fun aRefusalAfterDoubtShowsThatTheDialogWorks() {
        assertEquals(AccessDialog.Expected, AccessDialog.Doubtful.afterRefusal(rationaleBefore = false, rationaleAfter = true))
    }
}
