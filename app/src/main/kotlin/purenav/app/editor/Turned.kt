package purenav.app.editor

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import purenav.core.model.QuarterTurn

fun Modifier.turned(turn: QuarterTurn?): Modifier = if (turn == null) this else layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val picture = measurable.measure(if (turn.swapsSides) Constraints.fixed(height, width) else Constraints.fixed(width, height))
    layout(width, height) {
        picture.placeWithLayer((width - picture.width) / 2, (height - picture.height) / 2) { rotationZ = turn.degrees.toFloat() }
    }
}
