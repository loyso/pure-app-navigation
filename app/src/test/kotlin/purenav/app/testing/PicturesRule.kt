package purenav.app.testing

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import coil3.size.Dimension
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment

@OptIn(DelicateCoilApi::class)
class PicturesRule : ExternalResource() {
    var damaged = emptySet<Long>()

    var thumbnailColor: Int? = null

    var painted: ((Long) -> Bitmap)? = null

    fun colorOf(id: Long): Int = colors[(id % colors.size).toInt()]

    val askedByViewer = CopyOnWriteArrayList<Long>()

    val askedWidths = ConcurrentHashMap<Long, Int>()

    private val pictures = Interceptor { chain ->
        val request = chain.request
        val id = request.data.toString().substringAfterLast('/').toLong()
        if (request.memoryCacheKey == null) askedByViewer += id else askedWidths[id] = (chain.size.width as Dimension.Pixels).px
        if (id in damaged) {
            ErrorResult(null, request, IOException("damaged"))
        } else {
            val image = painted?.invoke(id)?.asImage() ?: ColorDrawable(thumbnailColor.takeIf { request.memoryCacheKey != null } ?: colorOf(id)).asImage()
            SuccessResult(image, request, DataSource.DISK)
        }
    }

    private val colors = listOf(Color.rgb(0x8E, 0xB8, 0xE5), Color.rgb(0xE5, 0xB0, 0x8E), Color.rgb(0x9C, 0xD3, 0x9B), Color.rgb(0xC8, 0x3C, 0x3C))

    override fun before() {
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(RuntimeEnvironment.getApplication()).components { add(pictures) }.build())
    }

    override fun after() {
        SingletonImageLoader.reset()
    }
}
