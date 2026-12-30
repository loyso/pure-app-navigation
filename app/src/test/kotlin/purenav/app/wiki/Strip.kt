package purenav.app.wiki

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.io.File

data class Frame(val label: String, val picture: Bitmap)

data class Strip(val title: String, val frames: List<Frame>)

fun List<Strip>.saveTo(file: File) {
    val frameHeight = first().frames.first().picture.run { height * FRAME_WIDTH / width }
    val rowHeight = TITLE_HEIGHT + LABEL_HEIGHT + frameHeight + GAP
    val sheet = Bitmap.createBitmap(GAP + maxOf { it.frames.size } * (FRAME_WIDTH + GAP), GAP + size * rowHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sheet)
    canvas.drawColor(Color.WHITE)
    forEachIndexed { row, strip ->
        val top = GAP + row * rowHeight
        canvas.drawText(strip.title, GAP.toFloat(), top + TITLE_SIZE, text(TITLE_SIZE, Typeface.DEFAULT_BOLD))
        strip.frames.forEachIndexed { column, frame ->
            val left = GAP + column * (FRAME_WIDTH + GAP)
            canvas.drawText(frame.label, left.toFloat(), top + TITLE_HEIGHT + LABEL_SIZE, text(LABEL_SIZE, Typeface.DEFAULT))
            val place = Rect(left, top + TITLE_HEIGHT + LABEL_HEIGHT, left + FRAME_WIDTH, top + TITLE_HEIGHT + LABEL_HEIGHT + frameHeight)
            canvas.drawBitmap(frame.picture, null, place, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawRect(place, outline)
        }
    }
    file.parentFile?.mkdirs()
    file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, LOSSLESS, it) }
}

private fun text(size: Float, typeface: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.BLACK
    textSize = size
    this.typeface = typeface
}

private val outline = Paint().apply {
    color = Color.GRAY
    style = Paint.Style.STROKE
}

private const val FRAME_WIDTH = 200
private const val GAP = 12
private const val TITLE_HEIGHT = 28
private const val TITLE_SIZE = 20f
private const val LABEL_HEIGHT = 22
private const val LABEL_SIZE = 15f
private const val LOSSLESS = 100
