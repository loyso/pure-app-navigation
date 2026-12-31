package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditOperationTest {
    @Test
    fun fourTurnsAreNoEdit() {
        val turns = generateSequence(EditOperation.Nothing) { it.turned() }.take(5).toList()
        assertEquals(listOf(null, 90, 180, 270, null), turns.map { (it as? EditOperation.Rotate)?.turn?.degrees })
        assertEquals(EditOperation.Nothing, turns.last())
        assertTrue(turns.all { it.canTurn })
    }

    @Test
    fun aStartedCropDoesNotTurn() {
        val crop = EditOperation.Crop(CropFrame(0f, 0f, 0.5f, 1f))
        assertFalse(crop.canTurn)
        assertEquals(crop, crop.turned())
    }
}
