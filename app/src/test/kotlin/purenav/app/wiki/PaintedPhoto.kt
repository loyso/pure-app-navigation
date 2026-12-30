package purenav.app.wiki

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

const val PAINTED_WIDTH = 800
const val PAINTED_HEIGHT = 600

fun paintedPhoto(id: Long, watched: Long): Bitmap {
    val bitmap = Bitmap.createBitmap(PAINTED_WIDTH, PAINTED_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(if (id == watched) WATCHED else OTHERS[(id % OTHERS.size).toInt()])
    val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = PAINTED_HEIGHT / 2f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    val metrics = number.fontMetrics
    canvas.drawText("$id", PAINTED_WIDTH / 2f, (PAINTED_HEIGHT - metrics.ascent - metrics.descent) / 2f, number)
    val edge = Paint().apply {
        color = SHADE
        style = Paint.Style.STROKE
        strokeWidth = EDGE
    }
    canvas.drawRect(EDGE / 2, EDGE / 2, PAINTED_WIDTH - EDGE / 2, PAINTED_HEIGHT - EDGE / 2, edge)
    return bitmap
}

private const val EDGE = 24f
private val SHADE = Color.argb(0x50, 0, 0, 0)
private val WATCHED = Color.rgb(0xD9, 0x5F, 0x02)
private val OTHERS = listOf(Color.rgb(0x5B, 0x7F, 0xA6), Color.rgb(0x7C, 0x9B, 0xBC), Color.rgb(0x46, 0x68, 0x8D))
