package purenav.app.transition

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.test.core.app.ApplicationProvider
import coil3.Image
import coil3.asImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import purenav.app.PureApplication
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@RunWith(RobolectricTestRunner::class)
class PhotoRequestsTest {
    private val app = ApplicationProvider.getApplicationContext<PureApplication>()
    private val loader = app.imageLoader.get()
    private val photo = MediaData(MediaId(5), "content://media/external/images/media/5", 4000, 3000, 0)

    @Test
    fun anotherVersionStartsOnThePictureThatWasSeen() = runTest {
        val seen = ColorDrawable(Color.GREEN).asImage()
        loader.memoryCache!![MemoryCache.Key("seen")] = MemoryCache.Value(seen)
        assertSame(seen, firstImageOf(viewerPhotoRequest(app, photo.contentUri, until = MemoryCache.Key("seen"))))
    }

    @Test
    fun theGridCachesEachThumbnailUnderItsPhotosKey() {
        assertEquals(THUMBNAIL, gridPhotoRequest(app, photo).memoryCacheKey)
    }

    @Test
    fun aResizedCellStartsOnTheThumbnailItHad() = runTest {
        val thumbnail = ColorDrawable(Color.MAGENTA).asImage()
        loader.memoryCache!![MemoryCache.Key(THUMBNAIL)] = MemoryCache.Value(thumbnail)
        assertSame(thumbnail, firstImageOf(gridPhotoRequest(app, photo)))
    }

    @Test
    fun theViewerNeverStoresItsFullImageUnderTheThumbnailKey() {
        val request = viewerPhotoRequest(app, photo.contentUri)
        assertNotEquals(THUMBNAIL, request.memoryCacheKey)
        assertEquals(MemoryCache.Key(THUMBNAIL), request.placeholderMemoryCacheKey)
    }

    @Test
    fun theViewerStartsOnTheGridsCachedThumbnail() = runTest {
        val thumbnail = ColorDrawable(Color.MAGENTA).asImage()
        loader.memoryCache!![MemoryCache.Key(THUMBNAIL)] = MemoryCache.Value(thumbnail)
        assertSame(thumbnail, firstImageOf(viewerPhotoRequest(app, photo.contentUri)))
    }

    @Test
    fun withoutAThumbnailTheViewerStartsEmpty() = runTest {
        loader.memoryCache!!.clear()
        assertNull(firstImageOf(viewerPhotoRequest(app, photo.contentUri)))
    }

    @Test
    fun aNewVersionOfThePhotoHasAThumbnailOfItsOwn() {
        val edited = photo.copy(contentUri = "content://media/external/images/media/6", versions = 2)
        assertNotEquals(THUMBNAIL, gridPhotoRequest(app, edited).memoryCacheKey)
    }

    private suspend fun firstImageOf(request: ImageRequest): Image? {
        var first: Image? = null
        loader.execute(request.newBuilder().target(onStart = { first = it }).build())
        return first
    }

    private companion object {
        const val THUMBNAIL = "grid-content://media/external/images/media/5"
    }
}
