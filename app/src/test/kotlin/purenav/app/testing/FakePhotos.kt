package purenav.app.testing

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler

private val colors = listOf(Color.rgb(0x8E, 0xB8, 0xE5), Color.rgb(0xE5, 0xB0, 0x8E), Color.rgb(0x9C, 0xD3, 0x9B))

@OptIn(ExperimentalCoilApi::class)
@Composable
fun WithFakePhotos(content: @Composable () -> Unit) {
    val handler = AsyncImagePreviewHandler { request ->
        val id = request.data.toString().substringAfterLast('/').toInt()
        ColorDrawable(colors[id % colors.size]).asImage()
    }
    CompositionLocalProvider(LocalInspectionMode provides true, LocalAsyncImagePreviewHandler provides handler, content = content)
}
