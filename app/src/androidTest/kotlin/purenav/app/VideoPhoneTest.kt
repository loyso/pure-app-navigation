package purenav.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoPhoneTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resolver = instrumentation.targetContext.contentResolver
    private val video: Uri = insertVideo()
    private val id = ContentUris.parseId(video)

    private val usualSpeed = run("settings get global animator_duration_scale").toFloatOrNull() ?: 1f

    @get:Rule
    val access: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)

    @After
    fun putBack() {
        run("settings put global animator_duration_scale $usualSpeed")
        resolver.delete(video, null, null)
    }

    @Test
    fun aVideoOpensFromTheGridPlaysToItsEndAndGoesBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            await("Video $id, 3 seconds").click()
            await("Play")
            await("00:00")
            SystemClock.sleep(SETTLED_MS)
            val page = await("Video $id, 320 × 240").bounds()
            val before = partAboveTheControls(page)
            await("Play").click()
            await("Pause")
            await("Play")
            SystemClock.sleep(SETTLED_MS)
            val after = partAboveTheControls(page)
            assertTrue("The surface still shows the first frame", !before.sameAs(after))
            run("settings put global animator_duration_scale $SLOWLY")
            SystemClock.sleep(SETTLED_MS)
            instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            awaitNo("Play")
            val flying = partAboveTheControls(page)
            val toTheLast = flying.pixelsUnlike(after)
            val toTheFirst = flying.pixelsUnlike(before)
            assertTrue("The flying picture differs from the last frame in $toTheLast pixels and from the first in $toTheFirst. ${listOf(before, after, flying).map { b -> (0 until b.width step 90).map { x -> Integer.toHexString(b.getPixel(x, b.height / 2)) } }} ${run("getprop debug.hwui.drawing_enabled")}", toTheLast < toTheFirst)
        }
    }

    private fun partAboveTheControls(page: Rect): Bitmap {
        val screen = instrumentation.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        val videoHeight = page.width() * 3 / 4
        return Bitmap.createBitmap(screen, page.left, page.centerY() - videoHeight / 2, page.width(), videoHeight / 4)
    }

    private fun Bitmap.pixelsUnlike(other: Bitmap): Int {
        val here = pixels()
        val there = other.pixels()
        return here.indices.count { listOf(Color::red, Color::green, Color::blue).any { part -> abs(part(here[it]) - part(there[it])) > VISIBLE } }
    }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private fun run(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText().trim() }

    private fun await(text: String): AccessibilityNodeInfo {
        val end = SystemClock.uptimeMillis() + PATIENCE_MS
        val seen = linkedSetOf<String>()
        while (SystemClock.uptimeMillis() < end) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) instrumentation.uiAutomation.clearCache()
            val nodes = instrumentation.uiAutomation.rootInActiveWindow?.withAllBelow().orEmpty()
            nodes.find { text in it.words() }?.let { return it }
            seen += nodes.flatMap { it.words() }.joinToString()
            SystemClock.sleep(POLL_MS)
        }
        throw AssertionError("No \"$text\" on the screen, only:\n${seen.joinToString("\n")}")
    }

    private fun awaitNo(text: String) {
        val end = SystemClock.uptimeMillis() + PATIENCE_MS
        while (text in wordsOnTheScreen()) {
            check(SystemClock.uptimeMillis() < end) { "\"$text\" is still on the screen" }
            SystemClock.sleep(POLL_MS)
        }
    }

    private fun wordsOnTheScreen(): List<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) instrumentation.uiAutomation.clearCache()
        return instrumentation.uiAutomation.rootInActiveWindow?.withAllBelow().orEmpty().flatMap { it.words() }
    }

    private fun AccessibilityNodeInfo.withAllBelow(): List<AccessibilityNodeInfo> = listOf(this) + (0 until childCount).mapNotNull(::getChild).flatMap { it.withAllBelow() }

    private fun AccessibilityNodeInfo.words() = listOfNotNull(contentDescription?.toString(), text?.toString())

    private fun AccessibilityNodeInfo.click() {
        assertTrue(generateSequence(this) { it.parent }.first { it.isClickable }.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun AccessibilityNodeInfo.bounds() = Rect().also(::getBoundsInScreen)

    private fun insertVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "purenav-phone-test-${System.nanoTime()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values))
        val threeSeconds = instrumentation.context.assets.open("three-seconds.mp4")
        resolver.openOutputStream(uri).use { requireNotNull(it); threeSeconds.copyTo(it) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    private companion object {
        const val PATIENCE_MS = 15_000L
        const val POLL_MS = 100L
        const val SETTLED_MS = 1_000L
        const val SLOWLY = 300
        const val VISIBLE = 60
    }
}
