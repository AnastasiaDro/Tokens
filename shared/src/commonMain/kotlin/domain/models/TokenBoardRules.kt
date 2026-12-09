package domain.models

import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoard
import domain.repository.TokenChange

private const val REVISION_STEP = 1L

fun TokenBoard.toggled(id: String): TokenChange = marked(id) { !it }

fun TokenBoard.checked(id: String, checked: Boolean): TokenChange = marked(id) { checked }

private fun TokenBoard.marked(id: String, transform: (Boolean) -> Boolean): TokenChange {
    val next = withTokens(tokens.map { if (it.id == id) it.copy(isChecked = transform(it.isChecked)) else it })
    val changed = next != this
    return TokenChange(next, changed, changed && !completed && next.completed)
}

/** New IDs are supplied by the caller so this transformation remains deterministic. */
fun TokenBoard.resized(count: Int, newIds: List<String> = emptyList()): TokenBoard {
    require(count in MIN_TOKEN_COUNT..MAX_TOKEN_COUNT)
    require(newIds.size == (count - tokens.size).coerceAtLeast(NO_ADDED_TOKENS))
    if (count == tokens.size) return this
    val marks = resizeTokenProgress(tokens.map { it.isChecked }, count)
    return withTokens(marks.mapIndexed { index, checked ->
        tokens.getOrNull(index)?.copy(isChecked = checked)
            ?: Token(checked, color, newIds[index - tokens.size])
    })
}

fun TokenBoard.cleared(): TokenBoard = withTokens(tokens.map { it.copy(isChecked = false) })

private fun TokenBoard.withTokens(next: List<Token>): TokenBoard =
    if (next == tokens) this else copy(tokens = next, revision = revision + REVISION_STEP)

private const val NO_ADDED_TOKENS = 0
