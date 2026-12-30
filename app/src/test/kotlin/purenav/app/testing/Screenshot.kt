package purenav.app.testing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage

fun SemanticsNodeInteraction.captureScreenshot(name: String) {
    drawAgain()
    captureRoboImage("src/test/screenshots/$name.png")
}

@OptIn(ExperimentalRoborazziApi::class)
fun SemanticsNodeInteraction.capturePixels(name: String): Bitmap {
    val file = "build/frames/$name.png"
    drawAgain()
    captureRoboImage(file, roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
    return BitmapFactory.decodeFile(file)
}

private fun SemanticsNodeInteraction.drawAgain() {
    val view: View = (fetchSemanticsNode().root as ViewRootForTest).view
    InstrumentationRegistry.getInstrumentation().runOnMainSync { view.invalidate() }
}
