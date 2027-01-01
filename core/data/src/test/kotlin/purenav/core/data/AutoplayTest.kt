package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import purenav.core.model.MediaId

class AutoplayTest {
    private val grid = listOf(seen(1, 0.5f), seen(2, 0.7f), seen(3, 1f), seen(4, 1f), seen(5, 0.2f))

    @Test
    fun theTopmostVideoStartsThoughItIsCutOffALittle() = assertEquals(MediaId(2), grid.next())

    @Test
    fun theNextVideoFollows() = assertEquals(MediaId(3), grid.next(after = 2))

    @Test
    fun afterTheLastTheTopmostPlaysAgain() = assertEquals(MediaId(2), grid.next(after = 4))

    @Test
    fun aLonelyVideoPlaysAgain() = assertEquals(MediaId(2), listOf(seen(2, 1f)).next(after = 2))

    @Test
    fun afterAVideoOutOfSightTheTopmostStarts() = assertEquals(MediaId(2), grid.next(after = 9))

    @Test
    fun anInterruptedVideoWinsWhenItIsBack() = assertEquals(MediaId(4), grid.next(interrupted = 4))

    @Test
    fun anInterruptedVideoThatIsHardlySeenLoses() {
        assertEquals(listOf(MediaId(2), MediaId(2), MediaId(2)), listOf(1L, 5L, 9L).map { grid.next(interrupted = it) })
    }

    @Test
    fun aVideoHalfSeenDoesNotStart() = assertNull(listOf(seen(1, 0.5f)).next())

    @Test
    fun aPlayingVideoStaysWhileAThirdOfItIsSeen() {
        assertEquals(listOf(true, true, false, false), listOf(1L, 2L, 5L, 9L).map { grid.keeps(MediaId(it)) })
    }

    @Test
    fun scrollingDownAndUpKeepsThePlayingVideoUntilItIsAlmostGone() {
        val shares = listOf(1f, 0.7f, 0.4f, 0.3f, 0.4f, 1f)
        assertEquals(listOf(true, true, true, false, true, true), shares.map { listOf(seen(1, it), seen(2, 1f)).keeps(MediaId(1)) })
    }

    @Test
    fun backAtTheTopTheTopVideoStartsWhenTheEarlierOneIsAlmostGone() {
        val top = listOf(seen(1, 1f), seen(2, 1f), seen(3, 0.3f))
        assertEquals(false to MediaId(1), top.keeps(MediaId(3)) to top.next(interrupted = 3))
    }

    @Test
    fun backAtTheTopTheEarlierVideoEndsAndTheRoundReachesTheTopVideo() {
        val top = listOf(seen(1, 1f), seen(2, 1f), seen(3, 1f), seen(4, 0.5f))
        val round = generateSequence(2L) { top.next(after = it)?.value }.take(5).toList()
        assertEquals(listOf(2L, 3L, 1L, 2L, 3L), round)
        assertEquals(MediaId(1), top.next(after = 4))
    }

    private fun List<VideoInSight>.next(after: Long? = null, interrupted: Long? = null) = nextToPlay(after?.let(::MediaId), interrupted?.let(::MediaId))

    private fun seen(id: Long, visible: Float) = VideoInSight(MediaId(id), visible)
}
