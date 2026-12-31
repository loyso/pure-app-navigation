package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import purenav.core.db.MediaRow

class EditStackTest {
    @Test
    fun undoneEditsLieAboveTheirSource() {
        val stack = stacksOf(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(3, "IMG_1_edit2.jpg"))).single()
        fun undoneSince(id: Long) = stack.undoneSince("content://media/external/images/media/$id").map { it.id }
        assertEquals(listOf(2L, 3L), undoneSince(1))
        assertEquals(listOf(3L), undoneSince(2))
        assertEquals(emptyList(), undoneSince(3))
        assertEquals(emptyList(), undoneSince(9))
    }

    @Test
    fun theNextEditGetsTheNextNumberBesideItsOriginal() {
        assertEquals(CopyPlace("external_primary", "DCIM/Camera/", "IMG_1_edit1.jpg"), placeAfter(photo(1, "IMG_1.heic")))
        assertEquals("IMG_1_edit8.jpg", placeAfter(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit7.jpg"), photo(3, "IMG_1_edit2.jpg"))?.name)
        assertEquals("Pictures/Download/", placeAfter(photo(1, "a.jpg", folder = "Download/"))?.folder)
        assertEquals("IMG_1_edit4_edit1.jpg", placeAfter(photo(1, "IMG_1_edit4.jpg"))?.name)
        assertEquals(null, placeAfter(photo(1, "IMG_1.jpg", folder = null)))
    }

    @Test
    fun editsLieOnTheirOriginalInTheOrderOfTheirNumbers() {
        val stacks = stacksOf(listOf(photo(4, "IMG_1_edit10.jpg"), photo(3, "IMG_1_edit2.jpg"), photo(2, "IMG_2.jpg"), photo(1, "IMG_1.jpg")))
        assertEquals(listOf(listOf(1L, 3L, 4L), listOf(2L)), stacks.map(::idsOf))
    }

    @Test
    fun anEditMayHaveAnotherFileType() {
        assertStacked(photo(1, "IMG_1.heic"), photo(2, "IMG_1_edit1.jpg"))
    }

    @Test
    fun anEditOfAPhotoInAFolderClosedToAppsLiesUnderPictures() {
        assertStacked(photo(1, "a.jpg", folder = "Download/trip/"), photo(2, "a_edit1.jpg", folder = "Pictures/Download/trip/"))
    }

    @Test
    fun editsWithoutTheirOriginalAreOrdinaryPhotos() {
        assertSeparate(photo(1, "IMG_1_edit1.jpg"), photo(2, "IMG_1_edit2.jpg"))
    }

    @Test
    fun anEditWithoutItsOriginalCanHaveEditsOfItsOwn() {
        assertStacked(photo(1, "IMG_1_edit1.jpg"), photo(2, "IMG_1_edit1_edit1.jpg"))
    }

    @Test
    fun nothingLiesOnAnEditThatHasAnOriginal() {
        val stacks = stacksOf(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(3, "IMG_1_edit1_edit1.jpg")))
        assertEquals(listOf(listOf(1L, 2L), listOf(3L)), stacks.map(::idsOf))
    }

    @Test
    fun theSameNameInAnotherPlaceIsAnotherPhoto() {
        assertSeparate(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg", folder = "Pictures/"))
        assertSeparate(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg").copy(volume = "1234-5678"))
        assertSeparate(photo(1, "IMG_1.jpg", folder = null), photo(2, "IMG_1_edit1.jpg", folder = null))
    }

    @Test
    fun anEditThatFitsTwoOriginalsStaysOnItsOwn() {
        assertSeparate(photo(1, "IMG_1.jpg"), photo(2, "IMG_1.dng"), photo(3, "IMG_1_edit1.jpg"))
    }

    @Test
    fun aVideoIsNeitherAnEditNorHasEdits() {
        assertSeparate(photo(1, "a.jpg"), video(2, "a_edit1.mp4"))
        assertSeparate(video(1, "a.mp4"), photo(2, "a_edit1.jpg"))
        assertStacked(photo(1, "a.jpg"), photo(2, "a_edit1.jpg"), beside = video(3, "a.mp4"))
    }

    private fun video(id: Long, name: String) = photo(id, name).copy(mimeType = "video/mp4", lengthMs = 1_000)

    private fun stacksOf(photos: List<MediaRow>) =
        photos.inStacks().groupBy { it.stackId }.values.map { stack -> stack.sortedBy { it.edit } }.map { EditStack(it.first(), it.drop(1)) }

    private fun placeAfter(vararg photos: MediaRow) = stacksOf(photos.toList()).single().placeOfNextEdit()

    private fun assertStacked(vararg photos: MediaRow, beside: MediaRow? = null) =
        assertEquals(listOf(photos.map { it.id }) + listOfNotNull(beside).map { listOf(it.id) }, stacksOf(photos.toList() + listOfNotNull(beside)).map(::idsOf))

    private fun assertSeparate(vararg photos: MediaRow) = assertEquals(photos.map { listOf(it.id) }, stacksOf(photos.toList()).map(::idsOf))

    private fun idsOf(stack: EditStack) = listOf(stack.original.id) + stack.edits.map { it.id }

    private fun photo(id: Long, name: String, folder: String? = "DCIM/Camera/") = MediaRow(
        id = id,
        contentUri = "content://media/external/images/media/$id",
        width = 100,
        height = 100,
        orientation = 0,
        dateTakenMs = 0,
        mimeType = "image/jpeg",
        volume = "external_primary",
        displayName = name,
        folder = folder,
    )
}
