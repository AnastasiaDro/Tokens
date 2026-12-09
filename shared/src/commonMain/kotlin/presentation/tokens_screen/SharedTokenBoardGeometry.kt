package presentation.tokens_screen

data class TokenBoardGeometry(
    val columns: Int,
    val rows: Int,
    val diameter: Int,
    val gap: Int,
    val horizontalGap: Int = gap,
) {
    fun rowWidth(items: Int): Int = items * diameter + (items - SINGLE_ITEM).coerceAtLeast(NO_SIZE) * horizontalGap
    val height: Int get() = rows * diameter + (rows - SINGLE_ITEM).coerceAtLeast(NO_SIZE) * gap
}

/** All dimensions are pixels. */
fun calculateTokenBoardGeometry(
    width: Int,
    height: Int,
    count: Int,
    preferredDiameter: Int,
    preferredGap: Int,
    minimumDiameter: Int,
    wideLayout: Boolean = false,
): TokenBoardGeometry {
    if (count <= NO_SIZE) return TokenBoardGeometry(SINGLE_ITEM, NO_SIZE, NO_SIZE, NO_SIZE)
    val preferredColumns = minOf(count, if (wideLayout) SHARED_WIDE_BOARD_COLUMNS else SHARED_PHONE_BOARD_COLUMNS)
    val preferred = geometryForColumns(width, height, count, preferredColumns, preferredDiameter, preferredGap, minimumDiameter)
    if (preferred.diameter >= minimumDiameter) return preferred

    val best = (SINGLE_ITEM..count).map { columns ->
        geometryForColumns(width, height, count, columns, preferredDiameter, NO_SIZE, minimumDiameter)
    }.maxWith(compareBy<TokenBoardGeometry> { it.diameter }
        .thenBy { -kotlin.math.abs(it.columns - preferredColumns) })
    return geometryForColumns(width, height, count, best.columns, preferredDiameter, preferredGap, best.diameter)
}

fun geometryForColumns(
    width: Int, height: Int, count: Int, columns: Int,
    preferredDiameter: Int, preferredGap: Int, minimumDiameter: Int,
): TokenBoardGeometry {
    if (count <= NO_SIZE) return TokenBoardGeometry(SINGLE_ITEM, NO_SIZE, NO_SIZE, NO_SIZE)
    val rows = ((count + columns - SINGLE_ITEM) / columns).coerceAtLeast(SINGLE_ITEM)
    val rawDiameter = minOf(width / columns, height / rows, preferredDiameter).coerceAtLeast(NO_SIZE)
    val floor = minOf(minimumDiameter, rawDiameter)
    val horizontalGap = if (columns > SINGLE_ITEM) (width - columns * floor) / (columns - SINGLE_ITEM) else preferredGap
    val verticalGap = if (rows > SINGLE_ITEM) (height - rows * floor) / (rows - SINGLE_ITEM) else preferredGap
    val gap = minOf(preferredGap, horizontalGap, verticalGap).coerceAtLeast(NO_SIZE)
    val diameter = minOf(
        (width - (columns - SINGLE_ITEM) * gap) / columns,
        (height - (rows - SINGLE_ITEM) * gap) / rows,
        preferredDiameter,
    ).coerceAtLeast(NO_SIZE)
    val remainingHorizontalGap = if (columns > SINGLE_ITEM) {
        (width - columns * diameter) / (columns - SINGLE_ITEM)
    } else NO_SIZE
    val expandedHorizontalGap = minOf(diameter / RADIUS_DIVISOR, remainingHorizontalGap).coerceAtLeast(gap)
    return TokenBoardGeometry(columns, rows, diameter, gap, expandedHorizontalGap)
}

const val SHARED_PHONE_BOARD_COLUMNS = 5
const val SHARED_WIDE_BOARD_COLUMNS = 10
private const val SINGLE_ITEM = 1
private const val NO_SIZE = 0
private const val RADIUS_DIVISOR = 2
