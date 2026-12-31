package purenav.core.db

import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.MediaWire
import kotlin.test.Test
import kotlin.test.assertEquals

class MappersTest {
    private val wire = MediaWire(
        id = 42,
        contentUri = "content://media/external/images/media/42",
        width = 4000,
        height = 3000,
        orientation = 0,
        dateTakenMs = 1_700_000_000_000,
        mimeType = "image/jpeg",
        volume = "external_primary",
        displayName = "IMG_42.jpg",
        folder = "DCIM/Camera/",
        lengthMs = 65_000,
    )

    private val stack = StackRow(42, "content://media/external/images/media/42", 4000, 3000, 0, 1_700_000_000_000, versions = 3, version = 1, lengthMs = 65_000)

    @Test
    fun wireToRowCopiesEveryField() {
        assertEquals(
            MediaRow(42, "content://media/external/images/media/42", 4000, 3000, 0, 1_700_000_000_000, "image/jpeg", "external_primary", "IMG_42.jpg", "DCIM/Camera/", lengthMs = 65_000),
            wire.toRow(),
        )
    }

    @Test
    fun aStackMapsToMediaData() {
        assertEquals(
            MediaData(MediaId(42), "content://media/external/images/media/42", 4000, 3000, 1_700_000_000_000, versions = 3, version = 1, lengthMs = 65_000),
            stack.toMediaData(),
        )
    }

    @Test
    fun quarterTurnsSwapWidthAndHeight() {
        for (orientation in listOf(90, 270)) {
            val data = stack.copy(orientation = orientation).toMediaData()
            assertEquals(3000 to 4000, data.width to data.height, "orientation $orientation")
        }
    }

    @Test
    fun halfTurnKeepsWidthAndHeight() {
        val data = stack.copy(orientation = 180).toMediaData()
        assertEquals(4000 to 3000, data.width to data.height)
    }

    @Test
    fun unknownSizeStaysUnknownAndGivesSquare() {
        val data = stack.copy(width = 0, height = 0, orientation = 90).toMediaData()
        assertEquals(1f, data.aspectRatio)
    }
}
