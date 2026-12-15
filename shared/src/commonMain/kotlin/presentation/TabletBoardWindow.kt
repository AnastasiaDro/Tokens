package presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun isTabletBoardWindow(width: Dp, height: Dp): Boolean =
    minOf(width, height) >= TABLET_MIN_SHORT_EDGE

private val TABLET_MIN_SHORT_EDGE = 600.dp
