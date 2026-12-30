package purenav.app.transition

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MotionScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionTest {
    private val scheme = MotionScheme.expressive()

    @Test
    fun navigationOnlyFadesSoTheSharedPhotoCarriesTheMotion() {
        assertEquals(fadeIn(scheme.flightFade()), scheme.flight().targetContentEnter)
        assertEquals(fadeOut(scheme.flightFade()), scheme.flight().initialContentExit)
    }

    @Test
    fun thePhotoAndTheFadesEndTogether() {
        val end = scheme.flightTime().inWholeMilliseconds
        assertEquals(end, scheme.flightBounds<Float>().duration())
        assertEquals(end, scheme.flightFade<Float>().duration())
    }

    @Test
    fun aFlightIsTheLibrarysMotionUntilItArrives() {
        val end = scheme.flightTime().inWholeMilliseconds
        for (tenth in 1..10) {
            val millis = end * tenth / 10
            assertEquals(scheme.slowSpatialSpec<Float>().after(millis), scheme.flightBounds<Float>().after(millis), 0.02f)
        }
    }

    @Test
    fun thePhotoStillMovesWhenItArrives() {
        val end = scheme.flightTime().inWholeMilliseconds
        val lastTenth = scheme.flightBounds<Float>().after(end) - scheme.flightBounds<Float>().after(end * 9 / 10)
        assertTrue(lastTenth > 0.01f, "the last tenth of the time covers $lastTenth of the way")
    }

    private fun FiniteAnimationSpec<Float>.after(millis: Long): Float =
        vectorize(Float.VectorConverter).let { spec ->
            val from = Float.VectorConverter.convertToVector(0f)
            val to = Float.VectorConverter.convertToVector(1f)
            spec.getValueFromNanos(millis * 1_000_000, from, to, Float.VectorConverter.convertToVector(0f)).value
        }

    private fun FiniteAnimationSpec<Float>.duration(): Long =
        vectorize(Float.VectorConverter).let { spec ->
            val anywhere = Float.VectorConverter.convertToVector(0f)
            spec.getDurationNanos(anywhere, Float.VectorConverter.convertToVector(1f), anywhere) / 1_000_000
        }
}
