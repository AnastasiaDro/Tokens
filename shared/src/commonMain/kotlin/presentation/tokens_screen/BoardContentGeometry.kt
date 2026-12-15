package presentation.tokens_screen

data class BoardContentGeometry(
    val boardWidth: Int,
    val boardHeight: Int,
    val tokens: TokenBoardGeometry,
    val photoSize: Int,
    val photoBelow: Boolean,
    val photoTop: Int? = null,
    val boardLeft: Int = NO_SIZE,
    val photoLeft: Int? = null,
    val boardTop: Int = NO_SIZE,
)

/** The menu can use the empty corner unless it intersects the actual token or photo bounds. */
fun BoardContentGeometry.overlapsTopEndControl(width: Int, height: Int, controlSize: Int): Boolean {
    val controlLeft = width - controlSize
    val tokensTop = boardTop + (boardHeight - tokens.height) / CENTER_DIVISOR
    val tokensRight = boardLeft + (boardWidth + tokens.rowWidth(tokens.columns)) / CENTER_DIVISOR
    val tokensOverlap = tokens.rows > NO_SIZE && tokensTop < controlSize && tokensRight > controlLeft
    val photoTop = this.photoTop ?: if (photoBelow) height - photoSize else (height - photoSize) / CENTER_DIVISOR
    val photoRight = photoLeft?.plus(photoSize)
        ?: if (photoBelow || this.photoTop != null) (width + photoSize) / CENTER_DIVISOR else width
    val photoOverlaps = photoSize > NO_SIZE && photoTop < controlSize && photoRight > controlLeft
    return tokensOverlap || photoOverlaps
}

fun boardContentGeometry(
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
    val base = calculateTokenBoardGeometry(width, height, count, preferredDiameter, preferredGap, minimumDiameter, wideLayout)
    val below = height > width
    if (!showPhoto) return BoardContentGeometry(width, height, base, NO_SIZE, below)
    if (largePortraitLayout && below) {
        return photoAboveCenteredBoard(width, height, base, preferredPhotoSize * TABLET_PHOTO_SIZE_MULTIPLIER,
            preferredGap * TABLET_PHOTO_GAP_MULTIPLIER, minimumDiameter)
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

internal fun tabletBoardContentGeometry(
    width: Int,
    height: Int,
    count: Int,
    preferredDiameter: Int,
    preferredGap: Int,
    minimumDiameter: Int,
    showPhoto: Boolean,
    photoLimit: Int,
    photoGap: Int,
    groupInset: Int,
    portrait: Boolean,
    portraitHorizontalGap: Int,
    portraitShift: Int,
): BoardContentGeometry {
    val base = calculateTokenBoardGeometry(width, height, count, preferredDiameter, preferredGap, minimumDiameter)
    if (portrait) {
        val tokens = base.copy(horizontalGap = minOf(base.horizontalGap, portraitHorizontalGap))
        if (showPhoto) {
            val lastPossibleTop = height - tokens.height
            val photo = minOf(photoLimit, width / PHOTO_CROSS_AXIS_DIVISOR, lastPossibleTop - photoGap)
            if (photo >= minimumDiameter) {
                // Anchor the first row as for a single row. Grow down, then use the top margin.
                val anchor = (height - tokens.diameter) / CENTER_DIVISOR + portraitShift
                val gridTop = anchor.coerceIn(photo + photoGap, lastPossibleTop)
                // SharedTokenBoard centers its rows. Keep its swipe area extended to the bottom.
                val boardTop = gridTop * CENTER_DIVISOR - lastPossibleTop
                return BoardContentGeometry(width, height - boardTop, tokens, photo, false,
                    photoTop = gridTop - photoGap - photo, boardTop = boardTop)
            }
        }
        val shift = minOf(portraitShift, (height - tokens.height) / CENTER_DIVISOR)
        val topInset = shift * CENTER_DIVISOR
        return BoardContentGeometry(width, height - topInset, tokens, NO_SIZE, true, boardTop = topInset)
    }
    if (!showPhoto) return BoardContentGeometry(width, height, base, NO_SIZE, false)

    // Measure the occupied row at the original diameter. Save space by giving up expanded gaps first.
    val gapCount = (base.columns - SINGLE_ITEM).coerceAtLeast(NO_SIZE)
    val tokenWidth = base.columns * base.diameter
    val groupWidth = width - groupInset * CENTER_DIVISOR
    val available = groupWidth - tokenWidth - photoGap
    val compactGap = if (gapCount == NO_SIZE) NO_SIZE else
        minOf(preferredGap, (available - minimumDiameter) / gapCount).coerceAtLeast(NO_SIZE)
    val rowWidth = tokenWidth + gapCount * compactGap
    val photo = minOf(photoLimit, height, groupWidth - rowWidth - photoGap)
    if (photo < minimumDiameter) return BoardContentGeometry(width, height, base, NO_SIZE, false)
    val boardLeft = (width - rowWidth - photoGap - photo) / CENTER_DIVISOR
    return BoardContentGeometry(rowWidth, height, base.copy(horizontalGap = compactGap), photo, false,
        photoTop = (height - photo) / CENTER_DIVISOR, boardLeft = boardLeft,
        photoLeft = boardLeft + rowWidth + photoGap)
}

private fun photoAboveCenteredBoard(
    width: Int,
    height: Int,
    tokens: TokenBoardGeometry,
    photoLimit: Int,
    photoGap: Int,
    minimumDiameter: Int,
): BoardContentGeometry {
    val tokensTop = (height - tokens.height) / CENTER_DIVISOR
    val photo = minOf(photoLimit, width / PHOTO_CROSS_AXIS_DIVISOR, tokensTop - photoGap).coerceAtLeast(NO_SIZE)
    if (photo < minimumDiameter) return BoardContentGeometry(width, height, tokens, NO_SIZE, true)
    return BoardContentGeometry(width, height, tokens, photo, false, photoTop = tokensTop - photoGap - photo)
}

private const val NO_SIZE = 0
private const val SINGLE_ITEM = 1
private const val PHOTO_MAIN_AXIS_DIVISOR = 4
private const val PHOTO_CROSS_AXIS_DIVISOR = 2
private const val CENTER_DIVISOR = 2
private const val TABLET_PHOTO_SIZE_MULTIPLIER = 2
private const val TABLET_PHOTO_GAP_MULTIPLIER = 2
