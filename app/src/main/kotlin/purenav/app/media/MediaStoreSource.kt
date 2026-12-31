package purenav.app.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.database.Cursor
import android.database.SQLException
import android.net.Uri
import android.os.Build
import android.provider.MediaStore.Images.Media
import android.provider.MediaStore.Video.Media as Video
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import purenav.core.data.GalleryRead
import purenav.core.data.MediaSource
import purenav.core.model.MediaWire

class MediaStoreSource(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher,
) : MediaSource {
    override val changes: Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        for (collection in listOf(Media.EXTERNAL_CONTENT_URI, Video.EXTERNAL_CONTENT_URI)) resolver.registerContentObserver(collection, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    override suspend fun read(): GalleryRead = withContext(io) {
        try {
            val photos = query(Media.EXTERNAL_CONTENT_URI, photoColumns) ?: return@withContext GalleryRead.Failed
            val videos = query(Video.EXTERNAL_CONTENT_URI, videoColumns) ?: return@withContext GalleryRead.Failed
            GalleryRead.Complete(photos + videos)
        } catch (_: SecurityException) {
            GalleryRead.Failed
        } catch (_: SQLException) {
            GalleryRead.Failed
        }
    }

    private fun query(collection: Uri, columns: Array<String>): List<MediaWire>? =
        resolver.query(collection, columns, null, null, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toWire(collection)) }
        }

    private fun Cursor.toWire(collection: Uri): MediaWire {
        val id = long(Media._ID)
        return MediaWire(
            id = id,
            contentUri = ContentUris.withAppendedId(collection, id).toString(),
            width = int(Media.WIDTH),
            height = int(Media.HEIGHT),
            orientation = int(Media.ORIENTATION),
            dateTakenMs = long(Media.DATE_TAKEN).takeIf { it > 0 } ?: long(Media.DATE_ADDED).seconds.inWholeMilliseconds,
            mimeType = string(Media.MIME_TYPE).orEmpty(),
            volume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) string(Media.VOLUME_NAME) else null,
            displayName = string(Media.DISPLAY_NAME).orEmpty(),
            folder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) string(Media.RELATIVE_PATH) else null,
            lengthMs = if (collection == Video.EXTERNAL_CONTENT_URI) long(Video.DURATION) else null,
        )
    }

    private fun Cursor.int(column: String): Int =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getInt) ?: 0

    private fun Cursor.long(column: String): Long =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getLong) ?: 0

    private fun Cursor.string(column: String): String? =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getString)

    private val sharedColumns: List<String> = buildList {
        add(Media._ID)
        add(Media.DATE_TAKEN)
        add(Media.DATE_ADDED)
        add(Media.WIDTH)
        add(Media.HEIGHT)
        add(Media.MIME_TYPE)
        add(Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Media.VOLUME_NAME)
            add(Media.RELATIVE_PATH)
        }
    }

    private val photoColumns: Array<String> = (sharedColumns + Media.ORIENTATION).toTypedArray()

    private val videoColumns: Array<String> = buildList {
        addAll(sharedColumns)
        add(Video.DURATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Video.ORIENTATION)
    }.toTypedArray()
}
