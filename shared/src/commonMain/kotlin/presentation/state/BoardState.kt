package presentation.state

import domain.repository.TokenBoard

enum class StorageFailure { READ, WRITE }

enum class TokenShape { CIRCLE }

data class TokenState(val id: String, val shape: TokenShape, val color: Int, val checked: Boolean)

data class BoardState(val tokens: List<TokenState>, val color: Int, val revision: Long) {
    val count: Int get() = tokens.size
}

fun TokenBoard.toState() = BoardState(
    tokens.map { TokenState(it.id, TokenShape.CIRCLE, color, it.isChecked) },
    color,
    revision,
)
