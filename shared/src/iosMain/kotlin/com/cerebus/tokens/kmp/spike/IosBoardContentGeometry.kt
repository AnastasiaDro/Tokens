package com.cerebus.tokens.kmp.spike

import presentation.tokens_screen.TokenBoardGeometry
import presentation.tokens_screen.calculateTokenBoardGeometry
import presentation.tokens_screen.geometryForColumns

internal data class IosBoardContentGeometry(
    val boardWidth: Int,
    val boardHeight: Int,
    val tokens: TokenBoardGeometry,
    val photoSize: Int,
    val photoBelow: Boolean,
)

/** All dimensions are pixels. The token diameter takes priority over the photo preview. */
internal fun iosBoardContentGeometry(
    width: Int,
    height: Int,
    count: Int,
    preferredDiameter: Int,
    preferredGap: Int,
    minimumDiameter: Int,
    wideLayout: Boolean,
    showPhoto: Boolean,
    preferredPhotoSize: Int,
): IosBoardContentGeometry {
    val base = calculateTokenBoardGeometry(width, height, count, preferredDiameter, preferredGap,
        minimumDiameter, wideLayout)
    val below = height > width
    if (!showPhoto) return IosBoardContentGeometry(width, height, base, NO_SIZE, below)

    val freeSpace = if (below) height - base.rows * base.diameter
        else width - base.columns * base.diameter
    val desiredPhoto = minOf(preferredPhotoSize,
        width / if (below) PHOTO_CROSS_AXIS_DIVISOR else PHOTO_MAIN_AXIS_DIVISOR,
        height / if (below) PHOTO_MAIN_AXIS_DIVISOR else PHOTO_CROSS_AXIS_DIVISOR)
    var photoGap = minOf(preferredGap, freeSpace).coerceAtLeast(NO_SIZE)
    var photo = minOf(desiredPhoto, freeSpace - photoGap).coerceAtLeast(NO_SIZE)
    if (photo < minimumDiameter) {
        photoGap = NO_SIZE
        photo = minOf(desiredPhoto, freeSpace).coerceAtLeast(NO_SIZE)
    }
    if (photo < minimumDiameter) return IosBoardContentGeometry(width, height, base, NO_SIZE, below)

    val boardWidth = if (below) width else width - photo - photoGap
    val boardHeight = if (below) height - photo - photoGap else height
    val tokens = geometryForColumns(boardWidth, boardHeight, count, base.columns,
        preferredDiameter, preferredGap, base.diameter)
    return IosBoardContentGeometry(boardWidth, boardHeight, tokens, photo, below)
}

/** Whether the top-right menu would cover a token or photo. */
internal fun IosBoardContentGeometry.overlapsMenu(width: Int, height: Int, menuSize: Int): Boolean {
    val menuLeft = width - menuSize
    val tokensTop = (boardHeight - tokens.height) / CENTER_DIVISOR
    val tokensRight = (boardWidth + tokens.rowWidth(tokens.columns)) / CENTER_DIVISOR
    val tokensOverlap = tokens.rows > NO_SIZE && tokensTop < menuSize && tokensRight > menuLeft
    val photoTop = if (photoBelow) height - photoSize else (height - photoSize) / CENTER_DIVISOR
    val photoRight = if (photoBelow) (boardWidth + photoSize) / CENTER_DIVISOR else width
    val photoOverlap = photoSize > NO_SIZE && photoTop < menuSize && photoRight > menuLeft
    return tokensOverlap || photoOverlap
}

private const val NO_SIZE = 0
private const val CENTER_DIVISOR = 2
private const val PHOTO_MAIN_AXIS_DIVISOR = 4
private const val PHOTO_CROSS_AXIS_DIVISOR = 2
