package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import purenav.core.data.GalleryRead
import purenav.core.model.MediaWire

@OptIn(ExperimentalCoroutinesApi::class)
class FakeMediaSourceTest {
    private val photo = wire(1)

    @Test
    fun aReadGivesTheGalleryAsItIs() = runTest {
        val source = FakeMediaSource()
        source.publish(listOf(photo))
        assertEquals<GalleryRead>(GalleryRead.Complete(listOf(photo)), source.read())
        source.fail()
        assertEquals<GalleryRead>(GalleryRead.Failed, source.read())
        assertEquals(2, source.readCount)
    }

    @Test
    fun aSilentGallerySaysNothingUntilItIsReadOrFails() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeMediaSource(initial = null)
        assertEquals(null, withTimeoutOrNull(1) { source.read() })
    }

    private fun wire(id: Long) = MediaWire(
        id = id,
        contentUri = "content://media/external/images/media/$id",
        width = 100,
        height = 100,
        orientation = 0,
        dateTakenMs = 0,
        mimeType = "image/jpeg",
        volume = null,
    )
}
