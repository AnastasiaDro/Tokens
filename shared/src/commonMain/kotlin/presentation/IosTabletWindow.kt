package presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun isIosTabletWindow(width: Dp, height: Dp): Boolean =
    minOf(width, height) >= IOS_TABLET_MIN_SHORT_EDGE

private val IOS_TABLET_MIN_SHORT_EDGE = 600.dp
