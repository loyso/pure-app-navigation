package purenav.app.media

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.app.RemoteAction
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import purenav.core.data.CopyPlace
import purenav.core.model.CropFrame
import purenav.core.model.EditOperation
import purenav.core.model.QuarterTurn

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MediaStorePhotoCopiesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val copies = RuntimeEnvironment.getApplication().run { MediaStorePhotoCopies(contentResolver, cacheDir, Dispatchers.Unconfined) }
    private val place = CopyPlace("external_primary", "DCIM/Camera/", "IMG_1_edit1.jpg")
    private val leftHalf = EditOperation.Crop(CropFrame(0f, 0f, 0.5f, 1f))
    private lateinit var gallery: FileGallery

    @Before
    fun setUp() {
        gallery = Robolectric.buildContentProvider(FileGallery::class.java).create(ProviderInfo().apply { authority = MediaStore.AUTHORITY }).get()
        gallery.folder = folder.root
    }

    @Test
    fun aNewCopyIsHiddenAtItsPlaceUntilItIsPublished() = runTest {
        val copy = checkNotNull(copies.create(place))
        val row = gallery.rows.values.single()
        assertEquals("IMG_1_edit1.jpg", row[Media.DISPLAY_NAME])
        assertEquals("DCIM/Camera/", row[Media.RELATIVE_PATH])
        assertEquals("image/jpeg", row[Media.MIME_TYPE])
        assertFalse(copies.isPublished(copy))
        assertTrue(copies.publish(copy))
        assertTrue(copies.isPublished(copy))
    }

    @Test
    fun onlyAnUnpublishedCopyIsDiscarded() = runTest {
        val hidden = checkNotNull(copies.create(place))
        copies.discardUnpublished(hidden)
        assertEquals(0, gallery.rows.size)
        assertFalse(copies.publish(hidden))
        val published = checkNotNull(copies.create(place))
        copies.publish(published)
        copies.discardUnpublished(published)
        assertEquals(1, gallery.rows.size)
        assertNull(copies.delete(listOf(published)))
        assertEquals(0, gallery.rows.size)
    }

    @Test
    fun oneDialogAsksForAllRefusedPhotos() = runTest {
        val (own, first, second) = List(3) { checkNotNull(copies.create(place)) }
        gallery.foreign += listOf(first, second).map { ContentUris.parseId(Uri.parse(it)) }
        val request = copies.delete(listOf(own, first, second)) as ConsentDialog
        assertEquals(gallery.dialog.intentSender, request.sender)
        assertEquals(listOf(first, second), gallery.askedFor.map(Uri::toString))
        assertEquals(gallery.foreign, gallery.rows.keys)
    }

    @Test
    @Config(sdk = [29])
    fun android10AsksForOnePhotoAtATime() = runTest {
        val (first, second) = List(2) { checkNotNull(copies.create(place)) }
        gallery.foreign += listOf(first, second).map { ContentUris.parseId(Uri.parse(it)) }
        assertEquals(gallery.dialog.intentSender, (copies.delete(listOf(first, second)) as ConsentDialog).sender)
        gallery.foreign.clear()
        assertNull(copies.delete(listOf(first, second)))
        assertEquals(0, gallery.rows.size)
    }

    @Test
    fun aFolderThatAndroidRefusesGivesNoCopy() = runTest {
        gallery.refuses = true
        assertNull(copies.create(place))
    }

    @Test
    fun theCopyHoldsTheKeptPartAndTheDate() = runTest {
        val source = photo { it.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:01:02 03:04:05") }
        val copy = checkNotNull(copies.create(place))
        assertTrue(copies.write(copy, source, leftHalf))
        val picture = pictureOf(copy)
        assertEquals(40 to 40, picture.width to picture.height)
        assertRed(picture.getPixel(20, 20))
        assertEquals("2026:01:02 03:04:05", ExifInterface(gallery.fileOf(Uri.parse(copy)).path).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
    }

    @Test
    fun aPhotoOnItsSideIsCroppedAsItIsSeen() = runTest {
        val source = photo { it.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()) }
        val copy = checkNotNull(copies.create(place))
        assertTrue(copies.write(copy, source, EditOperation.Crop(CropFrame(0f, 0f, 1f, 0.5f))))
        val picture = pictureOf(copy)
        assertEquals(40 to 40, picture.width to picture.height)
        assertRed(picture.getPixel(20, 20))
        val orientation = ExifInterface(gallery.fileOf(Uri.parse(copy)).path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        assertTrue(orientation in setOf(ExifInterface.ORIENTATION_UNDEFINED, ExifInterface.ORIENTATION_NORMAL))
    }

    @Test
    fun aTurnIsANoteBesideTheUprightPixels() = runTest {
        val source = photo { it.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()) }
        val copy = checkNotNull(copies.create(place))
        assertTrue(copies.write(copy, source, EditOperation.Rotate(QuarterTurn.Left)))
        assertEquals(40 to 80, pictureOf(copy).run { width to height })
        val file = gallery.fileOf(Uri.parse(copy))
        assertEquals(ExifInterface.ORIENTATION_ROTATE_270, ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0))
        val seen = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
        assertEquals(80 to 40, seen.width to seen.height)
        assertRed(seen.getPixel(20, 20))
    }

    @Test
    fun aSourceThatIsGoneOrDamagedIsNotWritten() = runTest {
        val copy = checkNotNull(copies.create(place))
        assertFalse(copies.write(copy, "content://media/external/images/media/999", leftHalf))
        val damaged = photo {}
        gallery.fileOf(Uri.parse(damaged)).writeText("no picture")
        assertFalse(copies.write(copy, damaged, leftHalf))
    }

    private fun photo(tag: (ExifInterface) -> Unit): String {
        val picture = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        Canvas(picture).apply {
            drawColor(Color.BLUE)
            drawRect(0f, 0f, 40f, 40f, Paint().apply { color = Color.RED })
        }
        val address = checkNotNull(gallery.insert(Media.EXTERNAL_CONTENT_URI, ContentValues()))
        val file = gallery.fileOf(address)
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file.path).apply(tag).saveAttributes()
        return address.toString()
    }

    private fun pictureOf(copy: String): Bitmap = BitmapFactory.decodeFile(gallery.fileOf(Uri.parse(copy)).path)

    private fun assertRed(color: Int) = assertTrue(Color.red(color) > 200 && Color.blue(color) < 60, "color ${Integer.toHexString(color)}")
}

class FileGallery : ContentProvider() {
    val rows = mutableMapOf<Long, MutableMap<String, Any?>>()
    lateinit var folder: File
    var refuses = false
    val foreign = mutableSetOf<Long>()
    var askedFor = emptyList<Uri>()
    val dialog: PendingIntent by lazy { PendingIntent.getActivity(context, 0, Intent("dialog"), PendingIntent.FLAG_IMMUTABLE) }

    fun fileOf(uri: Uri) = File(folder, "${ContentUris.parseId(uri)}.jpg")

    override fun onCreate() = true

    override fun insert(uri: Uri, values: ContentValues?): Uri {
        if (refuses) throw IllegalArgumentException("Primary directory not allowed")
        val id = (rows.keys.maxOrNull() ?: 0) + 1
        rows[id] = checkNotNull(values).valueSet().associateTo(mutableMapOf()) { it.key to it.value }
        return ContentUris.withAppendedId(uri, id)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val columns = checkNotNull(projection)
        return MatrixCursor(columns).apply { rows[ContentUris.parseId(uri)]?.let { row -> addRow(columns.map { row[it] }) } }
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        val row = rows[ContentUris.parseId(uri)] ?: return 0
        checkNotNull(values).valueSet().forEach { row[it.key] = it.value }
        return 1
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val id = ContentUris.parseId(uri)
        if (id in foreign) throw RecoverableSecurityException(SecurityException("Not yours"), "Not yours", RemoteAction(Icon.createWithData(byteArrayOf(), 0, 0), "Allow", "Allow", dialog))
        return if (rows.remove(id) == null) 0 else 1
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        askedFor = checkNotNull(checkNotNull(extras).getParcelable("clip_data", ClipData::class.java)).run { List(itemCount) { getItemAt(it).uri } }
        return Bundle().apply { putParcelable("result", dialog) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = ParcelFileDescriptor.open(fileOf(uri), ParcelFileDescriptor.parseMode(mode))

    override fun getType(uri: Uri): String? = null
}
