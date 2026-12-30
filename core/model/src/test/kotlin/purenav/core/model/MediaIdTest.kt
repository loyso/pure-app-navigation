package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MediaIdTest {
    @Test
    fun equalValuesAreEqual() {
        assertEquals(MediaId(42), MediaId(42))
    }

    @Test
    fun distinctValuesAreUnequal() {
        assertNotEquals(MediaId(1), MediaId(2))
    }
}
