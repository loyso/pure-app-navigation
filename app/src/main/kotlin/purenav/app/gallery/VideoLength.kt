package purenav.app.gallery

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import purenav.core.model.MediaData

fun MediaData.shownLength(): String? = wholeSeconds()?.let { DateUtils.formatElapsedTime(it.inWholeSeconds) }

@Composable
fun MediaData.spokenLength(): String? {
    val locale = LocalConfiguration.current.locales[0]
    return wholeSeconds()?.toComponents { hours, minutes, seconds, _ ->
        val parts = listOf(hours to MeasureUnit.HOUR, minutes to MeasureUnit.MINUTE, seconds to MeasureUnit.SECOND).filter { (amount, _) -> amount.toLong() > 0 }
        MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE).formatMeasures(*parts.map { (amount, unit) -> Measure(amount, unit) }.toTypedArray())
    }
}

private fun MediaData.wholeSeconds(): Duration? = lengthMs?.takeIf { it > 0 }?.let { maxOf(it.milliseconds.inWholeSeconds.seconds, 1.seconds) }
