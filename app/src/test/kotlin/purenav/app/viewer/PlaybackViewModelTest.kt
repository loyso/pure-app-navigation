package purenav.app.viewer

import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import purenav.app.playback.Players
import purenav.app.testing.FakePlayer
import purenav.core.testing.FakeSettingsStore

@RunWith(RobolectricTestRunner::class)
class PlaybackViewModelTest {
    private val players = mutableListOf<FakePlayer>()
    private val pool = Players(limit = 1) { FakePlayer().also { players += it } }
    private val saved = SavedStateHandle()
    private val settings = FakeSettingsStore()
    private val vm = PlaybackViewModel(saved, settings, pool)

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
    fun anotherVideoTakesThePlayerOverPaused() {
        vm.open(FIRST)
        players.single().play()
        vm.open(SECOND)
        vm.close(FIRST)
        assertEquals(SECOND, vm.playback.value?.contentUri)
        assertEquals(Triple(SECOND, false, false), players.single().run { Triple(address, playWhenReady, isReleased) })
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
    fun aVideoIsMutedAtFirstAndLeavesTheSoundToOtherApps() {
        vm.open(FIRST)
        assertEquals(0f to false, players.last().run { volume to silencesOthers })
        vm.onSwitchSound()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1f to true, players.last().run { volume to silencesOthers })
        vm.onSwitchSound()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0f to false, players.last().run { volume to silencesOthers })
    }

    @Test
    fun theNextVideoIsHeardToo() {
        vm.onSwitchSound()
        shadowOf(Looper.getMainLooper()).idle()
        vm.open(FIRST)
        assertEquals(1f to true, players.last().run { volume to silencesOthers })
    }

    @Test
    fun thePlaceSurvivesTheEndOfTheProcess() {
        vm.open(FIRST)
        players.last().seekTo(42_000)
        val restored = SavedStateHandle.createHandle(saved.savedStateProvider().saveState(), null)
        PlaybackViewModel(restored, settings, pool).open(FIRST)
        assertEquals(42_000, players.last().currentPosition)
    }

    private companion object {
        const val FIRST = "content://media/external/video/media/1"
        const val SECOND = "content://media/external/video/media/2"
    }
}
