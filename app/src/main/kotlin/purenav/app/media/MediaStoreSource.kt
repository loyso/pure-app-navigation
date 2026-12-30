package purenav.app.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.database.Cursor
import android.database.SQLException
import android.os.Build
import android.provider.MediaStore.Images.Media
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import purenav.core.data.GalleryRead
import purenav.core.data.MediaSource
import purenav.core.model.MediaWire

class MediaStoreSource(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher,
) : MediaSource {
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun observe(): Flow<GalleryRead> =
        merge(galleryChanges(), refreshes)
            .onStart { emit(Unit) }
            .conflate()
            .map { read() }
            .flowOn(io)

    override fun refresh() {
        refreshes.tryEmit(Unit)
    }

    private fun galleryChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(Media.EXTERNAL_CONTENT_URI, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    private fun read(): GalleryRead = try {
        query()?.let(GalleryRead::Complete) ?: GalleryRead.Failed
    } catch (_: SecurityException) {
        GalleryRead.Failed
    } catch (_: SQLException) {
        GalleryRead.Failed
    }

    private fun query(): List<MediaWire>? =
        resolver.query(Media.EXTERNAL_CONTENT_URI, projection, null, null, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toWire()) }
        }

    private fun Cursor.toWire(): MediaWire {
        val id = long(Media._ID)
        return MediaWire(
            id = id,
            contentUri = ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, id).toString(),
            width = int(Media.WIDTH),
            height = int(Media.HEIGHT),
            orientation = int(Media.ORIENTATION),
            dateTakenMs = long(Media.DATE_TAKEN).takeIf { it > 0 } ?: long(Media.DATE_ADDED).seconds.inWholeMilliseconds,
            mimeType = string(Media.MIME_TYPE).orEmpty(),
            volume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) string(Media.VOLUME_NAME) else null,
            displayName = string(Media.DISPLAY_NAME).orEmpty(),
            folder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) string(Media.RELATIVE_PATH) else null,
        )
    }

    private fun Cursor.int(column: String): Int =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getInt) ?: 0

    private fun Cursor.long(column: String): Long =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getLong) ?: 0

    private fun Cursor.string(column: String): String? =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getString)

    private val projection: Array<String> = buildList {
        add(Media._ID)
        add(Media.DATE_TAKEN)
        add(Media.DATE_ADDED)
        add(Media.WIDTH)
        add(Media.HEIGHT)
        add(Media.ORIENTATION)
        add(Media.MIME_TYPE)
        add(Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Media.VOLUME_NAME)
            add(Media.RELATIVE_PATH)
        }
    }.toTypedArray()
}
