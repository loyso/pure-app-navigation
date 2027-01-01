package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import purenav.core.model.MediaId

class AutoplayTest {
    private val grid = listOf(seen(1, 0.9f), seen(2, 1f), seen(3, 1f), seen(4, 0.2f))

    @Test
    fun theFirstWholeVideoStarts() = assertEquals(MediaId(2), grid.nextToPlay(after = null))

    @Test
    fun theNextWholeVideoFollows() = assertEquals(MediaId(3), grid.nextToPlay(after = MediaId(2)))

    @Test
    fun afterTheLastTheFirstPlaysAgain() = assertEquals(MediaId(2), grid.nextToPlay(after = MediaId(3)))

    @Test
    fun aLonelyVideoPlaysAgain() = assertEquals(MediaId(2), listOf(seen(2, 1f)).nextToPlay(after = MediaId(2)))

    @Test
    fun afterAVideoOutOfSightTheFirstStarts() = assertEquals(MediaId(2), grid.nextToPlay(after = MediaId(9)))

    @Test
    fun aVideoCutOffDoesNotStart() = assertNull(listOf(seen(1, 0.9f)).nextToPlay(after = null))

    @Test
    fun aPlayingVideoStaysWhileHalfOfItIsSeen() {
        assertEquals(listOf(true, false, false), listOf(1L, 4L, 9L).map { grid.keeps(MediaId(it)) })
    }

    private fun seen(id: Long, visible: Float) = VideoInSight(MediaId(id), visible)
}
