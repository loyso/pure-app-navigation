package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PhotoTransitionKeyTest {
    @Test
    fun samePhotoAndRoleAreEqual() {
        assertEquals(
            PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Image),
            PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Image),
        )
    }

    @Test
    fun distinctPhotosAreUnequal() {
        assertNotEquals(
            PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Image),
            PhotoTransitionKey(MediaId(2), PhotoTransitionRole.Image),
        )
    }

    @Test
    fun distinctRolesAreUnequal() {
        assertNotEquals(
            PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Image),
            PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Container),
        )
    }
}
