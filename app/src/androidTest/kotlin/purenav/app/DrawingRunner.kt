package purenav.app

import android.os.ParcelFileDescriptor
import androidx.test.runner.AndroidJUnitRunner

class DrawingRunner : AndroidJUnitRunner() {
    override fun onStart() {
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand("setprop debug.hwui.drawing_enabled 1")).use { it.readBytes() }
        super.onStart()
    }
}
