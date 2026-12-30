package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoNameTest {
    @Test
    fun theNameOfAnEditIsReadBack() {
        assertEquals("IMG_1_edit3.jpg", editedName("IMG_1", 3))
        assertEquals(PhotoName("IMG_1", edit = 3), photoName(editedName("IMG_1", 3)))
    }

    @Test
    fun anOrdinaryNameHasNoEdit() {
        for (name in listOf("IMG_1.jpg", "IMG_1_edit.jpg", "IMG_1_edit0.jpg", "IMG_1_edit01.jpg", "_edit1.jpg", "IMG_1_edit1b.jpg", "IMG_1_edit99999999999.jpg")) {
            assertEquals(PhotoName(name.removeSuffix(".jpg"), edit = null), photoName(name))
        }
    }

    @Test
    fun anEditKnowsItsNumberAndTheNameItCameFrom() {
        assertEquals(PhotoName("IMG_1", edit = 1), photoName("IMG_1_edit1.jpg"))
        assertEquals(PhotoName("IMG_1", edit = 12), photoName("IMG_1_edit12.jpg"))
        assertEquals(PhotoName("a.b", edit = 2), photoName("a.b_edit2.jpg"))
    }

    @Test
    fun aNumberThatAndroidAddsToADoubleNameIsIgnored() {
        assertEquals(PhotoName("IMG_1", edit = 1), photoName("IMG_1_edit1 (2).jpg"))
    }

    @Test
    fun anEditOfAnEditLeadsBackToTheFirstName() {
        assertEquals("IMG_1", nameBeforeEdits("IMG_1.jpg"))
        assertEquals("IMG_1", nameBeforeEdits("IMG_1_edit2.jpg"))
        assertEquals("IMG_1", nameBeforeEdits("IMG_1_edit2_edit1.jpg"))
    }
}
