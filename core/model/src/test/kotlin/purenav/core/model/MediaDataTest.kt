package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class MediaDataTest {
    @Test
    fun aspectRatioIsWidthOverHeight() {
        assertEquals(4f / 3f, media(width = 4000, height = 3000).aspectRatio)
    }

    @Test
    fun unknownWidthGivesSquare() {
        assertEquals(1f, media(width = 0, height = 3000).aspectRatio)
    }

    @Test
    fun unknownHeightGivesSquare() {
        assertEquals(1f, media(width = 4000, height = 0).aspectRatio)
    }

    private fun media(width: Int, height: Int) = MediaData(
        id = MediaId(1),
        contentUri = "content://media/external/images/media/1",
        width = width,
        height = height,
        takenAtEpochMs = 0,
    )
}
