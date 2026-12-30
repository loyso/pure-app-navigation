package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals

class AccessTest {
    private val storage = "android.permission.READ_EXTERNAL_STORAGE"
    private val images = "android.permission.READ_MEDIA_IMAGES"
    private val selected = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    @Test
    fun requiredPermissionsPerApiLevel() {
        for (sdk in 26..32) assertEquals(listOf(storage), requiredPermissions(sdk), "API $sdk")
        assertEquals(listOf(images), requiredPermissions(33))
        for (sdk in 34..37) assertEquals(listOf(images, selected), requiredPermissions(sdk), "API $sdk")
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
            Triple(36, setOf(selected), Access.Partial),
            Triple(36, setOf(storage), Access.NeedsPermission),
        )
        for ((sdk, granted, expected) in table) {
            assertEquals(expected, interpretAccess(sdk, granted), "API $sdk with $granted")
        }
    }

    @Test
    fun grantingEverythingRequiredGivesFullAccessOnEveryApiLevel() {
        for (sdk in 26..37) {
            assertEquals(Access.Granted, interpretAccess(sdk, requiredPermissions(sdk).toSet()), "API $sdk")
        }
    }
}
