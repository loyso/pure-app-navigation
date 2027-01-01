package purenav.app.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.TextureView
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowView

@Implements(TextureView::class)
class CellCopies : ShadowView() {
    @Implementation
    fun isAvailable(): Boolean = color != null

    @Implementation
    fun getBitmap(width: Int, height: Int): Bitmap? = color?.let { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(it) } }

    @Implementation
    override fun draw(canvas: Canvas) = Unit

    companion object {
        var color: Int? = null
    }
}
