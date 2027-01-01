package purenav.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "notnight")
class AppIconTest {
    @Test
    fun theIconHasAOneColorVersion() {
        assertNotNull(icon().monochrome)
    }

    @Test
    fun theIconIsDifferentAtNight() {
        val day = icon().draw()
        RuntimeEnvironment.setQualifiers("+night")
        assertFalse(day.sameAs(icon().draw()))
    }

    private fun icon(): AdaptiveIconDrawable {
        val app = RuntimeEnvironment.getApplication()
        return assertIs<AdaptiveIconDrawable>(app.getDrawable(app.applicationInfo.icon))
    }

    private fun AdaptiveIconDrawable.draw(): Bitmap {
        val bitmap = Bitmap.createBitmap(intrinsicWidth, intrinsicHeight, Bitmap.Config.ARGB_8888)
        setBounds(0, 0, bitmap.width, bitmap.height)
        draw(Canvas(bitmap))
        return bitmap
    }
}
