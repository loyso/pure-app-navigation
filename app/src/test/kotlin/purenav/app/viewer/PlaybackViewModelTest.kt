package purenav.app.viewer

import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.testing.FakePlayer

@RunWith(RobolectricTestRunner::class)
class PlaybackViewModelTest {
    private val players = mutableListOf<FakePlayer>()
    private val saved = SavedStateHandle()
    private val vm = PlaybackViewModel(saved) { FakePlayer().also { players += it } }

    @Test
    fun aVideoOpensPausedAtItsStart() {
        vm.open(FIRST)
        assertEquals(FIRST, players.single().address)
        assertEquals(false to 0L, players.single().run { playWhenReady to currentPosition })
    }

    @Test
    fun openingTheSameVideoAgainKeepsItsPlayer() {
        vm.open(FIRST)
        vm.open(FIRST)
        assertEquals(1, players.size)
    }

    @Test
    fun anotherVideoGetsAPlayerAfterTheFirstIsReleased() {
        vm.open(FIRST)
        vm.open(SECOND)
        assertEquals(listOf(true, false), players.map { it.isReleased })
        vm.close(FIRST)
        assertEquals(SECOND, vm.playback.value?.contentUri)
    }

    @Test
    fun aClosedVideoOpensAgainPausedAtItsPlace() {
        vm.open(FIRST)
        players.last().run {
            seekTo(42_000)
            play()
        }
        vm.close(FIRST)
        assertNull(vm.playback.value)
        vm.open(FIRST)
        assertEquals(false to 42_000L, players.last().run { playWhenReady to currentPosition })
    }

    @Test
    fun anotherVideoStartsAtItsBeginning() {
        vm.open(FIRST)
        players.last().seekTo(42_000)
        vm.open(SECOND)
        assertEquals(0, players.last().currentPosition)
    }

    @Test
    fun thePlaceSurvivesTheEndOfTheProcess() {
        vm.open(FIRST)
        players.last().seekTo(42_000)
        val restored = SavedStateHandle.createHandle(saved.savedStateProvider().saveState(), null)
        PlaybackViewModel(restored) { FakePlayer().also { players += it } }.open(FIRST)
        assertEquals(42_000, players.last().currentPosition)
    }

    private companion object {
        const val FIRST = "content://media/external/video/media/1"
        const val SECOND = "content://media/external/video/media/2"
    }
}
