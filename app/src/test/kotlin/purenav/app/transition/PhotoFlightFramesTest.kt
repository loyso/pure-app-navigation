package purenav.app.transition

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.core.model.MediaId
import purenav.core.model.PhotoTransitionKey
import purenav.core.model.PhotoTransitionRole

@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class PhotoFlightFramesTest(private val shape: String) {
    @get:Rule
    val compose = createComposeRule()

    private val record = RoborazziOptions(taskType = RoborazziTaskType.Record)
    private lateinit var state: SeekableTransitionState<Boolean>
    private lateinit var scope: CoroutineScope

    @Test
    fun capture() {
        assumeTrue(System.getProperty("compare.contentScale") == "true")
        val width = if (shape == "landscape") 400 else 300
        val height = if (shape == "landscape") 300 else 400
        val photo = photo(width, height)
        val key = PhotoTransitionKey(MediaId(1), PhotoTransitionRole.Image)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            state = remember { SeekableTransitionState(false) }
            scope = rememberCoroutineScope()
            SharedTransitionLayout {
                rememberTransition(state, label = "flight").AnimatedContent(transitionSpec = { MotionScheme.expressive().flight() }) { open ->
                    CompositionLocalProvider(LocalSharedTransitionScope provides this@SharedTransitionLayout, LocalNavAnimatedContentScope provides this) {
                        Box(Modifier.fillMaxSize().background(Color.White)) {
                            val modifier = if (open) {
                                Modifier.fillMaxSize().wrapContentSize().aspectRatio(width.toFloat() / height).sharedMedia(key, FlightLayer.Photo)
                            } else {
                                Modifier.padding(start = 24.dp, top = 120.dp).size(96.dp).aspectRatio(1f).sharedMedia(key, FlightLayer.Thumbnail)
                            }
                            Image(photo, null, modifier, contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        shot("open", 0)
        play("open", true)
        play("back", false)
        play("reopen", true)
        for (step in 1..9) {
            compose.runOnUiThread { scope.launch { state.seekTo(step / 10f, targetState = false) } }
            repeat(3) { compose.mainClock.advanceTimeByFrame() }
            shot("swipe", step)
        }
        play("cancel", true)
    }

    private fun play(name: String, target: Boolean) {
        compose.runOnUiThread { scope.launch { state.animateTo(target) } }
        for (frame in 1..60) {
            compose.mainClock.advanceTimeByFrame()
            if (name != "reopen") shot(name, frame)
        }
    }

    private fun shot(name: String, frame: Int) {
        compose.onRoot().captureRoboImage("build/flight/$shape/${name}_%02d.png".format(frame), roborazziOptions = record)
    }

    private fun photo(width: Int, height: Int) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(0x8E, 0xB8, 0xE5))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.rgb(0xE5, 0x6B, 0x4E)
        canvas.drawCircle(width / 2f, height / 2f, 110f, paint)
        paint.color = android.graphics.Color.BLACK
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 12f
        canvas.drawRect(6f, 6f, width - 6f, height - 6f, paint)
    }.asImageBitmap()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shapes(): List<String> = listOf("landscape", "portrait")
    }
}
