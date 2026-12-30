package purenav.app.transition

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MotionScheme
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

fun MotionScheme.flight(): ContentTransform = ContentTransform(fadeIn(flightFade()), fadeOut(flightFade()))

fun <T> MotionScheme.flightBounds(): FiniteAnimationSpec<T> = lasting(flightTime(), easing = libraryMotion().untilArrival())

fun <T> MotionScheme.flightFade(): FiniteAnimationSpec<T> = lasting(flightTime(), LinearEasing)

fun MotionScheme.flightTime(): Duration = libraryMotion().arrival()

private fun MotionScheme.libraryMotion(): SpringSpec<Float> {
    val motion = slowSpatialSpec<Float>()
    check(motion is SpringSpec<Float> && motion.dampingRatio < 1) { "Expected a spring that reaches its goal, got $motion" }
    return motion
}

private fun SpringSpec<Float>.arrival(): Duration {
    val swing = sqrt(stiffness * (1 - dampingRatio * dampingRatio))
    return ((PI - acos(dampingRatio)) / swing).seconds
}

private fun SpringSpec<Float>.untilArrival(): Easing {
    val spring = FloatSpringSpec(dampingRatio, stiffness)
    val arrival = arrival()
    return Easing { fraction -> spring.getValueFromNanos((arrival * fraction.toDouble()).inWholeNanoseconds, 0f, 1f, 0f) }
}

private fun <T> lasting(time: Duration, easing: Easing): FiniteAnimationSpec<T> = tween(time.toInt(DurationUnit.MILLISECONDS), easing = easing)
