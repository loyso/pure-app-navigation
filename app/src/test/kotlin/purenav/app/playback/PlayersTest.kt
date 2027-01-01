package purenav.app.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.testing.FakePlayer

@RunWith(RobolectricTestRunner::class)
class PlayersTest {
    private val made = mutableListOf<FakePlayer>()
    private val takenBack = mutableListOf<Pair<String, Long>>()
    private val grid = Borrower { takenBack += "grid" to it }
    private val viewer = Borrower { takenBack += "viewer" to it }

    @Test
    fun atTheLimitTheNextBorrowerGetsTheSamePlayer() {
        val players = players(limit = 1)
        val first = players.lend(grid, FIRST, startMs = 0).player
        first.seekTo(42_000)
        first.play()
        val second = players.lend(viewer, SECOND, startMs = 7_000).player
        assertSame(first, second)
        assertEquals(listOf("grid" to 42_000L), takenBack)
        assertEquals(Triple(SECOND, 7_000L, false), made.single().run { Triple(address, currentPosition, playWhenReady) })
    }

    @Test
    fun aPlayingVideoGoesOnWithTheNextBorrower() {
        val players = players(limit = 1)
        players.lend(grid, FIRST, startMs = 0).player.run {
            seekTo(42_000)
            play()
        }
        players.lend(viewer, FIRST, startMs = 0)
        assertEquals(42_000L to true, made.single().run { currentPosition to playWhenReady })
    }

    @Test
    fun belowTheLimitEveryBorrowerHasAPlayer() {
        val players = players(limit = 2)
        assertNotSame(players.lend(grid, FIRST, startMs = 0).player, players.lend(viewer, SECOND, startMs = 0).player)
        assertEquals(emptyList(), takenBack)
    }

    @Test
    fun theLongestLentPlayerIsTakenBackFirst() {
        val players = players(limit = 2)
        players.lend(grid, FIRST, startMs = 0)
        players.lend(viewer, SECOND, startMs = 0)
        players.lend({}, THIRD, startMs = 0)
        assertEquals(listOf("grid"), takenBack.map { it.first })
        assertEquals(listOf(THIRD, SECOND), made.map { it.address })
    }

    @Test
    fun aBorrowerWhoTakesOverAVideoLeavesNoPlayerBehind() {
        val players = players(limit = 2)
        players.lend(grid, FIRST, startMs = 0)
        players.lend(viewer, SECOND, startMs = 0)
        players.lend(viewer, FIRST, startMs = 0)
        assertEquals(listOf(false, true), made.map { it.isReleased })
    }

    @Test
    fun aPlayerThatWasTakenBackCannotBeGivenBack() {
        val players = players(limit = 1)
        players.lend(grid, FIRST, startMs = 0)
        players.lend(viewer, FIRST, startMs = 0)
        players.giveBack(grid)
        assertEquals(false, made.single().isReleased)
        players.giveBack(viewer)
        assertEquals(true, made.single().isReleased)
    }

    private fun players(limit: Int) = Players(limit) { FakePlayer().also { made += it } }

    private companion object {
        const val FIRST = "content://media/external/video/media/1"
        const val SECOND = "content://media/external/video/media/2"
        const val THIRD = "content://media/external/video/media/3"
    }
}
