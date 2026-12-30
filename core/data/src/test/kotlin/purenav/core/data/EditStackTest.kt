package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import purenav.core.db.MediaRow
import purenav.core.model.MediaData
import purenav.core.model.MediaId

class EditStackTest {
    @Test
    fun anUndoneEditIsNotShownAndStaysInTheStack() {
        val photos = listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(3, "IMG_1_edit3.jpg"))
        fun shown(edit: Int?) = editStacks(photos, edit?.let { mapOf(1L to it) }.orEmpty()).single().run { shown.id to toMediaData().run { version to versions } }
        assertEquals(3L to (2 to 3), shown(null))
        assertEquals(3L to (2 to 3), shown(3))
        assertEquals(2L to (1 to 3), shown(1))
        assertEquals(1L to (0 to 3), shown(0))
    }

    @Test
    fun aShownEditThatWasDeletedGivesWayToTheOneBelow() {
        val stack = editStacks(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(4, "IMG_1_edit3.jpg")), mapOf(1L to 2)).single()
        assertEquals(2L, stack.shown.id)
    }

    @Test
    fun undoneEditsLieAboveTheirSource() {
        val stack = editStacks(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(3, "IMG_1_edit2.jpg"))).single()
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
        val stacks = editStacks(listOf(photo(4, "IMG_1_edit10.jpg"), photo(3, "IMG_1_edit2.jpg"), photo(2, "IMG_2.jpg"), photo(1, "IMG_1.jpg")))
        assertEquals(listOf(listOf(2L), listOf(1L, 3L, 4L)), stacks.map(::idsOf))
    }

    @Test
    fun theNewestVersionIsShownInThePlaceOfTheOriginal() {
        val original = photo(1, "IMG_1.jpg").copy(width = 400, height = 300, dateTakenMs = 10)
        val edit = photo(2, "IMG_1_edit1.jpg").copy(width = 200, height = 100, dateTakenMs = 99)
        assertEquals(
            MediaData(MediaId(1), edit.contentUri, 200, 100, takenAtEpochMs = 10, versions = 2),
            editStacks(listOf(edit, original)).single().toMediaData(),
        )
    }

    @Test
    fun aStackIsFoundByEachOfItsPhotos() {
        val stack = editStacks(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"))).single()
        assertTrue(MediaId(1) in stack)
        assertTrue(MediaId(2) in stack)
        assertFalse(MediaId(3) in stack)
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
        val stacks = editStacks(listOf(photo(1, "IMG_1.jpg"), photo(2, "IMG_1_edit1.jpg"), photo(3, "IMG_1_edit1_edit1.jpg")))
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

    private fun placeAfter(vararg photos: MediaRow) = editStacks(photos.toList()).single().placeOfNextEdit()

    private fun assertStacked(vararg photos: MediaRow) = assertEquals(listOf(photos.map { it.id }), editStacks(photos.toList()).map(::idsOf))

    private fun assertSeparate(vararg photos: MediaRow) = assertEquals(photos.map { listOf(it.id) }, editStacks(photos.toList()).map(::idsOf))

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
