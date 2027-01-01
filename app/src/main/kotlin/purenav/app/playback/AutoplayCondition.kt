package purenav.app.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

class AutoplayCondition @Inject constructor(@ApplicationContext private val context: Context) {
    private val power = context.getSystemService(PowerManager::class.java)
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)

    val isMet: Flow<Boolean> = callbackFlow {
        val check = { trySend(isMetNow()) }
        val powerSaving = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                check()
            }
        }
        val animations = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                check()
            }
        }
        val screenReader = AccessibilityManager.TouchExplorationStateChangeListener { check() }
        ContextCompat.registerReceiver(context, powerSaving, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        context.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, animations)
        accessibility.addTouchExplorationStateChangeListener(screenReader)
        check()
        awaitClose {
            context.unregisterReceiver(powerSaving)
            context.contentResolver.unregisterContentObserver(animations)
            accessibility.removeTouchExplorationStateChangeListener(screenReader)
        }
    }.conflate().distinctUntilChanged()

    private fun isMetNow() = !power.isPowerSaveMode && !accessibility.isTouchExplorationEnabled && hasAnimations()

    private fun hasAnimations() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0
}
