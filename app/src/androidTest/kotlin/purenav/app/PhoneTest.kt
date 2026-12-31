package purenav.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import coil3.imageLoader
import coil3.memory.MemoryCache
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import purenav.app.transition.gridCacheKey

@RunWith(AndroidJUnit4::class)
class PhoneTest {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val older: Uri = insertPhoto()
    private val newer: Uri = insertPhoto()
    private val video: Uri = insertVideo()
    private val olderId = ContentUris.parseId(older)
    private val newerId = ContentUris.parseId(newer)

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_IMAGES))
        .around(compose)

    @After
    fun removePhotos() {
        resolver.delete(older, null, null)
        resolver.delete(newer, null, null)
        resolver.delete(video, null, null)
    }

    @Test
    fun picksLargeThumbnailsPinchesThemSmallerOpensAPhotoSwipesToTheNextAndGoesBack() {
        await("Photo $olderId", substring = false)
        await("Photo $newerId", substring = false)
        val small = widthOf("Photo $newerId")
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Large").performClick()
        compose.waitUntil(10_000) { widthOf("Photo $newerId") > small }
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        compose.waitUntil(10_000) { compose.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
        val large = widthOf("Photo $newerId")
        compose.onNode(hasScrollAction()).performTouchInput {
            pinch(start0 = center - Offset(width / 3f, 0f), end0 = center - Offset(width / 5f, 0f), start1 = center + Offset(width / 3f, 0f), end1 = center + Offset(width / 5f, 0f))
        }
        compose.waitUntil(10_000) { widthOf("Photo $newerId") < large }
        compose.onNodeWithContentDescription("Photo $newerId").performClick()
        await("Photo $newerId, ", substring = true)
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Photo $newerId, ", substring = true)).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Photo $olderId, ", substring = true)).assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("Photo $olderId", substring = false)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Photo $olderId").assertIsDisplayed()
        compose.onAllNodes(hasContentDescription(" × ", substring = true)).assertCountEquals(0)
        changesTheThemeAndTheLanguageUnderTheOpenMenu()
    }

    @Test
    fun aVideoStandsInTheGridAndOpensAsItsFirstFrame() {
        val id = ContentUris.parseId(video)
        await("Video $id, 3 seconds", substring = false)
        compose.waitUntil(10_000) { compose.activity.imageLoader.memoryCache?.get(MemoryCache.Key(gridCacheKey(video.toString()))) != null }
        compose.onNodeWithContentDescription("Video $id, 3 seconds").performClick()
        await("Video $id, 320 × 240", substring = false)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Video $id, 320 × 240").assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit").assertDoesNotExist()
    }

    @Test
    fun someoneWhoAllowedPhotosGetsVideosWithoutADialog() {
        await("Photo $newerId", substring = false)
        compose.waitUntil(10_000) { compose.activity.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED }
    }

    private fun changesTheThemeAndTheLanguageUnderTheOpenMenu() {
        val activity = compose.activity
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.waitUntil(10_000) { activity.resources.configuration.isNightModeActive }
        assertSame(activity, compose.activity)
        compose.onNodeWithText("System").performClick()
        compose.onNodeWithText("ru").performClick()
        await("Фото $olderId", substring = false)
        assertSame(activity, compose.activity)
        compose.waitUntil(10_000) { compose.onNodeWithText("Тема").isDisplayed() }
        compose.onNodeWithText("en").performClick()
        await("Photo $olderId", substring = false)
        assertSame(activity, compose.activity)
        compose.waitUntil(10_000) { compose.onNodeWithText("Theme").isDisplayed() }
    }

    private fun widthOf(description: String): Float =
        compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot.width

    private fun await(description: String, substring: Boolean) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription(description, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun insertVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "purenav-phone-test-${System.nanoTime()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values))
        val threeSeconds = InstrumentationRegistry.getInstrumentation().context.assets.open("three-seconds.mp4")
        resolver.openOutputStream(uri).use { requireNotNull(it); threeSeconds.copyTo(it) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    private fun insertPhoto(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "purenav-phone-test-${System.nanoTime()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(0x8E, 0xB8, 0xE5)) }
        resolver.openOutputStream(uri).use { requireNotNull(it); bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        return uri
    }
}
