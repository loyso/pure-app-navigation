package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessTest {
    private val storage = "android.permission.READ_EXTERNAL_STORAGE"
    private val images = "android.permission.READ_MEDIA_IMAGES"
    private val videos = "android.permission.READ_MEDIA_VIDEO"
    private val selected = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    @Test
    fun requiredPermissionsPerApiLevel() {
        for (sdk in 26..32) assertEquals(listOf(storage), requiredPermissions(sdk), "API $sdk")
        assertEquals(listOf(images, videos), requiredPermissions(33))
        for (sdk in 34..37) assertEquals(listOf(images, videos, selected), requiredPermissions(sdk), "API $sdk")
    }

    @Test
    fun interpretAccessTable() {
        val table = listOf(
            Triple(26, emptySet(), Access.NeedsPermission),
            Triple(32, setOf(storage), Access.Granted),
            Triple(32, setOf(images), Access.NeedsPermission),
            Triple(33, emptySet(), Access.NeedsPermission),
            Triple(33, setOf(images), Access.Granted),
            Triple(33, setOf(storage), Access.NeedsPermission),
            Triple(34, emptySet(), Access.NeedsPermission),
            Triple(34, setOf(selected), Access.Partial),
            Triple(34, setOf(images, selected), Access.Granted),
            Triple(34, setOf(images), Access.Granted),
            Triple(34, setOf(images, videos, selected), Access.Granted),
            Triple(36, setOf(selected), Access.Partial),
            Triple(36, setOf(storage), Access.NeedsPermission),
        )
        for ((sdk, granted, expected) in table) {
            assertEquals(expected, interpretAccess(sdk, granted), "API $sdk with $granted")
        }
    }

    @Test
    fun onlySinceAndroid13CanVideosBeMissingBesidePhotos() {
        for (sdk in 26..32) assertFalse(seesPhotosButNoVideos(sdk, setOf(storage)), "API $sdk")
        for (sdk in 33..37) {
            assertTrue(seesPhotosButNoVideos(sdk, setOf(images)), "API $sdk")
            assertFalse(seesPhotosButNoVideos(sdk, setOf(images, videos)), "API $sdk")
            assertFalse(seesPhotosButNoVideos(sdk, setOf(selected)), "API $sdk")
        }
    }

    @Test
    fun grantingEverythingRequiredGivesFullAccessOnEveryApiLevel() {
        for (sdk in 26..37) {
            assertEquals(Access.Granted, interpretAccess(sdk, requiredPermissions(sdk).toSet()), "API $sdk")
        }
    }
}
