package purenav.app.playback

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AutoplayConditionTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val seen = mutableListOf<Boolean>()

    @Test
    fun batterySaverStopsIt() = follow {
        savePower(true)
        savePower(false)
    }

    @Test
    fun aScreenReaderStopsIt() = follow {
        val reader = shadowOf(context.getSystemService(AccessibilityManager::class.java))
        reader.setTouchExplorationEnabled(true)
        reader.setTouchExplorationEnabled(false)
    }

    @Test
    fun animationsTurnedOffStopIt() = follow {
        animate(0f)
        animate(1f)
    }

    private fun follow(change: () -> Unit) = runTest(UnconfinedTestDispatcher()) {
        backgroundScope.launch { AutoplayCondition(context).isMet.collect { seen += it } }
        change()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf(true, false, true), seen)
    }

    private fun savePower(on: Boolean) {
        shadowOf(context.getSystemService(PowerManager::class.java)).setIsPowerSaveMode(on)
        context.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun animate(scale: Float) {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        shadowOf(Looper.getMainLooper()).idle()
    }
}
