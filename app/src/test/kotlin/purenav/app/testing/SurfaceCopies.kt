package purenav.app.testing

import android.graphics.Bitmap
import android.os.Handler
import android.view.PixelCopy
import android.view.SurfaceView
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowPixelCopy

@Implements(PixelCopy::class)
class SurfaceCopies : ShadowPixelCopy() {
    companion object {
        var color: Int? = null

        @JvmStatic
        @Implementation(methodName = "request")
        fun copySurface(surface: SurfaceView, copy: Bitmap, listener: PixelCopy.OnPixelCopyFinishedListener, handler: Handler) {
            color?.let(copy::eraseColor)
            val answer = if (color == null) PixelCopy.ERROR_SOURCE_NO_DATA else PixelCopy.SUCCESS
            handler.post { listener.onPixelCopyFinished(answer) }
        }
    }
}
