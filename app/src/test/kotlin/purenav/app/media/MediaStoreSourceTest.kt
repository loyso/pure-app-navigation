package purenav.app.media

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import purenav.core.data.GalleryRead
import purenav.core.model.MediaWire

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MediaStoreSourceTest {
    private val resolver = RuntimeEnvironment.getApplication().contentResolver
    private lateinit var gallery: FakeGalleryProvider

    @Before
    fun setUp() {
        gallery = Robolectric.buildContentProvider(FakeGalleryProvider::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
            .get()
    }

    @Test
    fun mapsEveryColumnToMediaWire() = runTest {
        gallery.rows += photo(id = 7, dateTaken = 1_000, width = 400, height = 300, orientation = 90)
        val seen = collect()
        runCurrent()
        assertEquals(
            MediaWire(
                id = 7,
                contentUri = "content://media/external/images/media/7",
                width = 400,
                height = 300,
                orientation = 90,
                dateTakenMs = 1_000,
                mimeType = "image/jpeg",
                volume = "external_primary",
                displayName = "IMG_7.jpg",
                folder = "DCIM/Camera/",
            ),
            seen.last().single(),
        )
    }

    @Test
    fun missingDateTakenFallsBackToDateAddedInMilliseconds() = runTest {
        gallery.rows += photo(id = 1, dateTaken = null, dateAdded = 5)
        val seen = collect()
        runCurrent()
        assertEquals(5_000, seen.last().single().dateTakenMs)
    }

    @Test
    fun unknownSizeIsZero() = runTest {
        gallery.rows += photo(id = 1, width = null, height = null)
        val seen = collect()
        runCurrent()
        val wire = seen.last().single()
        assertEquals(0 to 0, wire.width to wire.height)
    }

    @Test
    fun emitsAgainWhenTheGalleryChanges() = runTest {
        gallery.rows += photo(id = 1)
        val seen = collect()
        runCurrent()
        gallery.rows += photo(id = 2)
        resolver.notifyChange(Media.EXTERNAL_CONTENT_URI, null)
        runCurrent()
        assertEquals(listOf(1L, 2L), seen.last().map { it.id })
    }

    @Test
    fun refreshQueriesAgain() = runTest {
        val source = source()
        val seen = collect(source)
        runCurrent()
        gallery.rows += photo(id = 3)
        source.refresh()
        runCurrent()
        assertEquals(listOf(3L), seen.last().map { it.id })
    }

    @Test
    fun aFailedReadSaysSoAndTheNextChangeIsRead() = runTest {
        val failures = listOf<() -> Cursor?>({ throw SecurityException() }, { throw SQLiteException() }, { null })
        for (failure in failures) {
            gallery.rows.clear()
            gallery.rows += photo(id = 1)
            gallery.failure = failure
            val seen = mutableListOf<GalleryRead>()
            val source = source()
            backgroundScope.launch { source.observe().collect { seen += it } }
            runCurrent()
            assertEquals(listOf<GalleryRead>(GalleryRead.Failed), seen)
            gallery.failure = null
            resolver.notifyChange(Media.EXTERNAL_CONTENT_URI, null)
            runCurrent()
            assertEquals(listOf(1L), (seen.last() as GalleryRead.Complete).photos.map { it.id })
        }
    }

    @Test
    fun aMistakeInTheQueryIsNotHidden() = runTest {
        gallery.failure = { throw IllegalArgumentException("no such column") }
        assertFailsWith<IllegalArgumentException> { source().observe().first() }
    }

    @Test
    fun stopsWatchingWhenNobodyCollects() = runTest {
        val job = backgroundScope.launch { source().observe().collect {} }
        runCurrent()
        assertEquals(1, observers().size)
        job.cancel()
        runCurrent()
        assertTrue(observers().isEmpty())
    }

    private fun observers() = shadowOf(resolver).getContentObservers(Media.EXTERNAL_CONTENT_URI)

    private fun TestScope.source() = MediaStoreSource(resolver, StandardTestDispatcher(testScheduler))

    private fun TestScope.collect(source: MediaStoreSource = source()): List<List<MediaWire>> {
        val seen = mutableListOf<List<MediaWire>>()
        backgroundScope.launch { source.observe().filterIsInstance<GalleryRead.Complete>().collect { seen += it.photos } }
        return seen
    }

    private fun photo(
        id: Long,
        dateTaken: Long? = 0,
        dateAdded: Long = 0,
        width: Int? = 100,
        height: Int? = 100,
        orientation: Int = 0,
    ) = mapOf(
        Media._ID to id,
        Media.DATE_TAKEN to dateTaken,
        Media.DATE_ADDED to dateAdded,
        Media.WIDTH to width,
        Media.HEIGHT to height,
        Media.ORIENTATION to orientation,
        Media.MIME_TYPE to "image/jpeg",
        Media.VOLUME_NAME to "external_primary",
        Media.DISPLAY_NAME to "IMG_$id.jpg",
        Media.RELATIVE_PATH to "DCIM/Camera/",
    )
}

class FakeGalleryProvider : ContentProvider() {
    val rows = mutableListOf<Map<String, Any?>>()
    var failure: (() -> Cursor?)? = null

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        failure?.let { return it() }
        val columns = projection ?: rows.firstOrNull()?.keys?.toTypedArray() ?: emptyArray()
        return MatrixCursor(columns).apply {
            rows.forEach { row -> addRow(columns.map { row[it] }) }
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
