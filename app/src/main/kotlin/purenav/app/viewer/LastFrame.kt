package purenav.app.viewer

import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.createBitmap
import androidx.core.view.descendants
import androidx.media3.common.Player
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun rememberLastFrame(player: Player?): ImageBitmap? {
    val window = LocalView.current as ViewGroup
    val stage = remember { Stage() }
    val frame = remember(player) {
        if (player == null && stage.hasPlayer) stage.lastFrame = window.descendants.filterIsInstance<SurfaceView>().firstOrNull()?.copyNow()
        stage.lastFrame
    }
    DisposableEffect(player) {
        stage.hasPlayer = player != null
        onDispose {}
    }
    return frame
}

private class Stage {
    var hasPlayer = false
    var lastFrame: ImageBitmap? = null
}

private fun SurfaceView.copyNow(): ImageBitmap? {
    val answer = CompletableFuture<Int>()
    val thread = HandlerThread("last frame").apply { start() }
    return try {
        val copy = createBitmap(width, height)
        PixelCopy.request(this, copy, answer::complete, Handler(thread.looper))
        copy.asImageBitmap().takeIf { answer.get(patience.inWholeMilliseconds, TimeUnit.MILLISECONDS) == PixelCopy.SUCCESS }
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: TimeoutException) {
        null
    } finally {
        thread.quitSafely()
    }
}

private val patience = 100.milliseconds
