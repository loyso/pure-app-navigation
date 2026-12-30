package purenav.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CropFrameTest {
    private val frame = CropFrame(0.2f, 0.2f, 0.8f, 0.8f)

    @Test
    fun aCornerMovesTwoEdges() {
        assertFrame(CropFrame(0.3f, 0.4f, 0.8f, 0.8f), frame.dragged(CropGrip(CropEdge.Start, CropEdge.Start), 0.1f, 0.2f, 0.1f, 0.1f))
        assertFrame(CropFrame(0.2f, 0.2f, 0.7f, 0.6f), frame.dragged(CropGrip(CropEdge.End, CropEdge.End), -0.1f, -0.2f, 0.1f, 0.1f))
    }

    @Test
    fun anEdgeIgnoresTheOtherDirection() {
        assertFrame(CropFrame(0.2f, 0.2f, 0.9f, 0.8f), frame.dragged(CropGrip(CropEdge.End, null), 0.1f, 0.5f, 0.1f, 0.1f))
        assertFrame(CropFrame(0.2f, 0.1f, 0.8f, 0.8f), frame.dragged(CropGrip(null, CropEdge.Start), 0.5f, -0.1f, 0.1f, 0.1f))
    }

    @Test
    fun edgesStopAtThePhotosEdge() {
        assertFrame(CropFrame(0f, 0f, 0.8f, 0.8f), frame.dragged(CropGrip(CropEdge.Start, CropEdge.Start), -5f, -5f, 0.1f, 0.1f))
        assertFrame(CropFrame(0.2f, 0.2f, 1f, 1f), frame.dragged(CropGrip(CropEdge.End, CropEdge.End), 5f, 5f, 0.1f, 0.1f))
    }

    @Test
    fun edgesStopAtTheSmallestSize() {
        assertFrame(CropFrame(0.7f, 0.6f, 0.8f, 0.8f), frame.dragged(CropGrip(CropEdge.Start, CropEdge.Start), 5f, 5f, 0.1f, 0.2f))
        assertFrame(CropFrame(0.2f, 0.2f, 0.3f, 0.4f), frame.dragged(CropGrip(CropEdge.End, CropEdge.End), -5f, -5f, 0.1f, 0.2f))
    }

    @Test
    fun aPhotoSmallerThanTheSmallestSizeKeepsItsFrame() {
        for (edge in CropEdge.entries) {
            assertFrame(CropFrame.WholePhoto, CropFrame.WholePhoto.dragged(CropGrip(edge, edge), 0.1f, 0.1f, 1.5f, 1.5f))
        }
    }

    @Test
    fun theWholeFrameMovesAndKeepsItsSize() {
        assertFrame(CropFrame(0.3f, 0.1f, 0.9f, 0.7f), frame.dragged(CropGrip.Whole, 0.1f, -0.1f, 0.1f, 0.1f))
        assertFrame(CropFrame(0.4f, 0f, 1f, 0.6f), frame.dragged(CropGrip.Whole, 5f, -5f, 0.1f, 0.1f))
    }

    @Test
    fun aFingerTakesTheEdgeItIsNearAndTheFrameFromItsMiddle() {
        assertEquals(CropGrip(CropEdge.Start, CropEdge.Start), gripAt(0.18f, 0.22f))
        assertEquals(CropGrip(CropEdge.End, null), gripAt(0.84f, 0.5f))
        assertEquals(CropGrip(null, CropEdge.End), gripAt(0.5f, 0.76f))
        assertEquals(CropGrip.Whole, gripAt(0.5f, 0.5f))
        assertNull(gripAt(0.1f, 0.5f))
        assertNull(gripAt(0.5f, 0.9f))
    }

    @Test
    fun inASmallFrameTheNearerEdgeWins() {
        val small = CropFrame(0.5f, 0.5f, 0.54f, 0.54f)
        assertEquals(CropGrip(CropEdge.Start, CropEdge.End), small.gripAt(0.51f, 0.53f, 0.05f, 0.05f))
    }

    private fun gripAt(x: Float, y: Float) = frame.gripAt(x, y, reachX = 0.05f, reachY = 0.05f)

    private fun assertFrame(expected: CropFrame, actual: CropFrame) {
        assertEquals(expected.left, actual.left, 0.0001f, "left of $actual")
        assertEquals(expected.top, actual.top, 0.0001f, "top of $actual")
        assertEquals(expected.right, actual.right, 0.0001f, "right of $actual")
        assertEquals(expected.bottom, actual.bottom, 0.0001f, "bottom of $actual")
    }
}
