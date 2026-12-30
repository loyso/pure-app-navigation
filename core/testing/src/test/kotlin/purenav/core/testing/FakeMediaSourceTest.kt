package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import purenav.core.data.GalleryRead
import purenav.core.model.MediaWire

@OptIn(ExperimentalCoroutinesApi::class)
class FakeMediaSourceTest {
    private val photo = wire(1)

    @Test
    fun observeStartsWithTheInitialSnapshot() = runTest {
        assertEquals<GalleryRead>(GalleryRead.Complete(listOf(photo)), FakeMediaSource(listOf(photo)).observe().first())
    }

    @Test
    fun refreshReEmitsTheCurrentSnapshotAndCountsTheCall() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeMediaSource(listOf(photo))
        val seen = mutableListOf<GalleryRead>()
        source.observe().onEach { seen += it }.launchIn(backgroundScope)
        source.refresh()
        assertEquals(List<GalleryRead>(2) { GalleryRead.Complete(listOf(photo)) }, seen)
        assertEquals(1, source.refreshCount)
    }

    @Test
    fun publishEmitsANewSnapshot() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeMediaSource()
        val seen = mutableListOf<GalleryRead>()
        source.observe().onEach { seen += it }.launchIn(backgroundScope)
        source.publish(listOf(photo))
        assertEquals(listOf<GalleryRead>(GalleryRead.Complete(emptyList()), GalleryRead.Complete(listOf(photo))), seen)
    }

    @Test
    fun aSilentGallerySaysNothingUntilItIsReadOrFails() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeMediaSource(initial = null)
        val seen = mutableListOf<GalleryRead>()
        source.observe().onEach { seen += it }.launchIn(backgroundScope)
        source.refresh()
        assertEquals(emptyList(), seen)
        source.fail()
        assertEquals(listOf<GalleryRead>(GalleryRead.Failed), seen)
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
