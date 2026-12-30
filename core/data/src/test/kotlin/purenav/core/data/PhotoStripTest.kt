package purenav.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import purenav.core.model.MediaId

class PhotoStripTest {
    private val seen = ids(5, 4, 3, 2, 1)

    @Test
    fun aStoredPhotoLiesAmongTheStoredOnes() {
        assertEquals(seen, photoStrip(stored = seen, current = MediaId(3), previous = ids(3)))
    }

    @Test
    fun aPhotoNeverSeenInTheListStandsAlone() {
        assertEquals(ids(9), photoStrip(stored = seen, current = MediaId(9), previous = ids(9)))
        assertEquals(ids(9), photoStrip(stored = seen, current = MediaId(9), previous = seen))
    }

    @Test
    fun anAddedPhotoJoinsTheStrip() {
        assertEquals(ids(6, 5, 4, 3, 2, 1), photoStrip(stored = ids(6, 5, 4, 3, 2, 1), current = MediaId(3), previous = seen))
    }

    @Test
    fun aDeletedCurrentPhotoKeepsItsPlace() {
        assertEquals(seen, photoStrip(stored = ids(5, 4, 2, 1), current = MediaId(3), previous = seen))
        assertEquals(seen, photoStrip(stored = ids(4, 3, 2, 1), current = MediaId(5), previous = seen))
        assertEquals(seen, photoStrip(stored = ids(5, 4, 3, 2), current = MediaId(1), previous = seen))
    }

    @Test
    fun itKeepsItsPlaceWhenItsNeighboursGoToo() {
        assertEquals(ids(5, 3, 1), photoStrip(stored = ids(5, 1), current = MediaId(3), previous = seen))
        assertEquals(ids(3, 1), photoStrip(stored = ids(1), current = MediaId(3), previous = seen))
    }

    @Test
    fun itStaysBesideItsNeighbourWhenPhotosAreAddedInFront() {
        assertEquals(ids(7, 6, 5, 4), photoStrip(stored = ids(7, 6, 4), current = MediaId(5), previous = ids(5, 4)))
    }

    @Test
    fun itIsGoneOnceAnotherPhotoIsCurrent() {
        val withDeleted = photoStrip(stored = ids(5, 4, 2, 1), current = MediaId(3), previous = seen)
        assertEquals(ids(5, 4, 2, 1), photoStrip(stored = ids(5, 4, 2, 1), current = MediaId(2), previous = withDeleted))
    }

    @Test
    fun withNothingLeftItStandsAlone() {
        assertEquals(ids(3), photoStrip(stored = emptyList(), current = MediaId(3), previous = seen))
        assertEquals(ids(3), photoStrip(stored = ids(8, 7), current = MediaId(3), previous = seen))
    }

    private fun ids(vararg values: Long) = values.map(::MediaId)
}
