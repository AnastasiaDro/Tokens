package presentation.tokens_screen

internal fun tokenBoardGeometry(
    width: Int,
    height: Int,
    count: Int,
    preferredDiameter: Int,
    preferredGap: Int,
    minimumDiameter: Int,
    wideLayout: Boolean = false,
): TokenBoardGeometry = calculateTokenBoardGeometry(
    width, height, count, preferredDiameter, preferredGap, minimumDiameter, wideLayout,
)

internal const val PHONE_BOARD_COLUMNS = SHARED_PHONE_BOARD_COLUMNS
internal const val WIDE_BOARD_COLUMNS = SHARED_WIDE_BOARD_COLUMNS

internal data class BoardContentGeometry(
    val boardWidth: Int,
    val boardHeight: Int,
    val tokens: TokenBoardGeometry,
    val photoSize: Int,
    val photoBelow: Boolean,
    val photoTop: Int? = null,
)

/** The menu can use the empty corner unless it intersects the actual token or photo bounds. */
internal fun BoardContentGeometry.overlapsTopEndControl(width: Int, height: Int, controlSize: Int): Boolean {
    val controlLeft = width - controlSize
    val tokensTop = (boardHeight - tokens.height) / CENTER_DIVISOR
    val tokensRight = (boardWidth + tokens.rowWidth(tokens.columns)) / CENTER_DIVISOR
    val tokensOverlap = tokens.rows > NO_SIZE && tokensTop < controlSize && tokensRight > controlLeft
    val photoTop = this.photoTop ?: if (photoBelow) height - photoSize else (height - photoSize) / CENTER_DIVISOR
    val photoRight = if (photoBelow || this.photoTop != null) (width + photoSize) / CENTER_DIVISOR else width
    val photoOverlaps = photoSize > NO_SIZE && photoTop < controlSize && photoRight > controlLeft
    return tokensOverlap || photoOverlaps
}

internal fun boardContentGeometry(
    width: Int,
    height: Int,
    count: Int,
    preferredDiameter: Int,
    preferredGap: Int,
    minimumDiameter: Int,
    wideLayout: Boolean,
    showPhoto: Boolean,
    preferredPhotoSize: Int,
    largePortraitLayout: Boolean = false,
): BoardContentGeometry {
    val base = tokenBoardGeometry(width, height, count, preferredDiameter, preferredGap, minimumDiameter, wideLayout)
    val below = height > width
    if (!showPhoto) return BoardContentGeometry(width, height, base, NO_SIZE, below)
    if (largePortraitLayout && below) {
        // Keep the full-height board centered; fit the photo into the space above its tokens.
        val tokensTop = (height - base.height) / CENTER_DIVISOR
        val photoGap = preferredGap * TABLET_PHOTO_GAP_MULTIPLIER
        val photo = minOf(preferredPhotoSize * TABLET_PHOTO_SIZE_MULTIPLIER,
            width / PHOTO_CROSS_AXIS_DIVISOR, tokensTop - photoGap).coerceAtLeast(NO_SIZE)
        if (photo < minimumDiameter) return BoardContentGeometry(width, height, base, NO_SIZE, below)
        return BoardContentGeometry(width, height, base, photo, false,
            photoTop = tokensTop - photoGap - photo)
    }
    // Reserve tokens first, allowing their gaps to shrink before reducing their diameter.
    val freeSpace = if (below) height - base.rows * base.diameter else width - base.columns * base.diameter
    val desiredPhoto = minOf(preferredPhotoSize,
        width / (if (below) PHOTO_CROSS_AXIS_DIVISOR else PHOTO_MAIN_AXIS_DIVISOR),
        height / (if (below) PHOTO_MAIN_AXIS_DIVISOR else PHOTO_CROSS_AXIS_DIVISOR))
    var photoGap = minOf(preferredGap, freeSpace).coerceAtLeast(NO_SIZE)
    var photo = minOf(desiredPhoto, freeSpace - photoGap).coerceAtLeast(NO_SIZE)
    if (photo < minimumDiameter) {
        photoGap = NO_SIZE
        photo = minOf(desiredPhoto, freeSpace).coerceAtLeast(NO_SIZE)
    }
    // The photo action remains in the menu when its preview cannot have a usable size.
    if (photo < minimumDiameter) return BoardContentGeometry(width, height, base, NO_SIZE, below)
    val boardWidth = if (below) width else width - photo - photoGap
    val boardHeight = if (below) height - photo - photoGap else height
    val tokens = geometryForColumns(boardWidth, boardHeight, count, base.columns, preferredDiameter, preferredGap, base.diameter)
    return BoardContentGeometry(boardWidth, boardHeight, tokens, photo, below)
}

private const val NO_SIZE = 0
private const val PHOTO_MAIN_AXIS_DIVISOR = 4
private const val PHOTO_CROSS_AXIS_DIVISOR = 2
private const val RADIUS_DIVISOR = 2
private const val CENTER_DIVISOR = 2
private const val TABLET_PHOTO_SIZE_MULTIPLIER = 2
private const val TABLET_PHOTO_GAP_MULTIPLIER = 2
