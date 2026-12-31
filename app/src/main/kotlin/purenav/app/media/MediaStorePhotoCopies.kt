package purenav.app.media

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.IntentSender
import android.database.SQLException
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import android.util.Size
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import purenav.core.data.ConsentRequest
import purenav.core.data.CopyPlace
import purenav.core.data.PhotoCopies
import purenav.core.model.EditOperation
import purenav.core.model.QuarterTurn

@RequiresApi(Build.VERSION_CODES.Q)
class MediaStorePhotoCopies(
    private val resolver: ContentResolver,
    private val scratch: File,
    private val io: CoroutineDispatcher,
) : PhotoCopies {
    override suspend fun create(place: CopyPlace): String? = withContext(io) {
        val copy = ContentValues().apply {
            put(Media.DISPLAY_NAME, place.name)
            put(Media.MIME_TYPE, "image/jpeg")
            put(Media.RELATIVE_PATH, place.folder)
            put(Media.IS_PENDING, 1)
        }
        unlessRefused { resolver.insert(Media.getContentUri(place.volume ?: MediaStore.VOLUME_EXTERNAL_PRIMARY), copy)?.toString() }
    }

    override suspend fun write(copy: String, source: String, operation: EditOperation): Boolean = withContext(io) {
        val draft = File(scratch, "edit-${ContentUris.parseId(Uri.parse(copy))}.jpg")
        try {
            write(decode(Uri.parse(source), operation), draft)
            describe(draft, Uri.parse(source), operation)
            resolver.openOutputStream(Uri.parse(copy), "w")?.use { target -> draft.inputStream().use { it.copyTo(target) } } != null
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: OutOfMemoryError) {
            false
        } finally {
            draft.delete()
        }
    }

    override suspend fun publish(copy: String): Boolean = withContext(io) {
        unlessRefused { resolver.update(Uri.parse(copy), ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null) } == 1
    }

    override suspend fun isPublished(copy: String): Boolean = withContext(io) {
        unlessRefused { resolver.query(Uri.parse(copy), arrayOf(Media.IS_PENDING), null, null, null)?.use { it.moveToFirst() && it.getInt(0) == 0 } } == true
    }

    override suspend fun discardUnpublished(copy: String) {
        if (!isPublished(copy)) withContext(io) { unlessRefused { resolver.delete(Uri.parse(copy), null, null) } }
    }

    override suspend fun delete(photos: List<String>): ConsentRequest? = withContext(io) {
        val refusals = photos.map(Uri::parse).mapNotNull { photo -> refusalToDelete(photo)?.let { photo to it } }
        if (refusals.isEmpty()) null else unlessRefused { dialogFor(refusals) }?.let(::ConsentDialog)
    }

    private fun refusalToDelete(photo: Uri): SecurityException? = try {
        unlessUnavailable { resolver.delete(photo, null, null) }
        null
    } catch (refusal: SecurityException) {
        refusal
    }

    private fun dialogFor(refusals: List<Pair<Uri, SecurityException>>): IntentSender? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> MediaStore.createDeleteRequest(resolver, refusals.map { it.first }).intentSender
        else -> refusals.firstNotNullOfOrNull { (_, refusal) -> (refusal as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender }
    }

    private fun <T> unlessRefused(request: () -> T): T? = try {
        unlessUnavailable(request)
    } catch (_: SecurityException) {
        null
    }

    private fun <T> unlessUnavailable(request: () -> T): T? = try {
        request()
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: SQLException) {
        null
    }

    private fun decode(source: Uri, operation: EditOperation): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source)) { decoder, picture, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            when (operation) {
                is EditOperation.Crop -> decoder.crop = operation.pixelsOf(picture.size)
                is EditOperation.Rotate -> Unit
            }
        }

    private fun EditOperation.Crop.pixelsOf(picture: Size): Rect {
        val kept = frame.inPixels(picture.width, picture.height)
        return Rect(kept.left, kept.top, kept.right, kept.bottom)
    }

    private fun write(picture: Bitmap, file: File) {
        val isWritten = file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        picture.recycle()
        if (!isWritten) throw IOException("The picture can't be written")
    }

    private fun describe(copy: File, source: Uri, operation: EditOperation) {
        val original = resolver.openInputStream(source)?.use(::ExifInterface)
        ExifInterface(copy.path).apply {
            datesInExif.forEach { tag -> original?.getAttribute(tag)?.let { setAttribute(tag, it) } }
            if (operation is EditOperation.Rotate) setAttribute(ExifInterface.TAG_ORIENTATION, orientationOf(operation.turn).toString())
            saveAttributes()
        }
    }

    private fun orientationOf(turn: QuarterTurn): Int = when (turn) {
        QuarterTurn.Right -> ExifInterface.ORIENTATION_ROTATE_90
        QuarterTurn.UpsideDown -> ExifInterface.ORIENTATION_ROTATE_180
        QuarterTurn.Left -> ExifInterface.ORIENTATION_ROTATE_270
    }

    private companion object {
        const val JPEG_QUALITY = 95
        val datesInExif = listOf(
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_SUBSEC_TIME,
            ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
        )
    }
}
