package presentation.settings_screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun ColorPreview(color: Int, description: String, tag: String, center: Density.() -> Offset) {
    Canvas(
        Modifier.absoluteOffset {
            val point = center()
            val radius = MARKER_RADIUS.toPx()
            IntOffset((point.x - radius).roundToInt(), (point.y - radius).roundToInt())
        }.size(MARKER_SIZE).testTag(tag).semantics {
            contentDescription = description
            stateDescription = colorHex(color)
        },
    ) {
        drawCircle(Color.White)
        drawCircle(Color(color), radius = (MARKER_RADIUS - MARKER_BORDER).toPx())
    }
}

private val MARKER_SIZE = 24.dp
private val MARKER_RADIUS = 12.dp
private val MARKER_BORDER = 2.dp
