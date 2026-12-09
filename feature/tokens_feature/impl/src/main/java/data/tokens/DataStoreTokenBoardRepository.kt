package data.tokens

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStoreFile
import data.persistence.*
import domain.models.Token
import domain.models.TokenColorSettings
import domain.models.MAX_RECENT_COLORS
import domain.models.recentColorsAfterConfirmation
import domain.models.toggled
import domain.models.checked
import domain.models.resized
import domain.models.cleared
import domain.repository.TokenBoard
import domain.repository.TokenBoardRepository
import domain.repository.TokenChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreTokenBoardRepository internal constructor(
    private val store: DataStore<TokensDocument>,
) : TokenBoardRepository {
    constructor(context: Context) : this(tokensStore(
        context.applicationContext.dataStoreFile("tokens.json"),
        { context.applicationContext.getSharedPreferences("TokensPreferences", Context.MODE_PRIVATE).all },
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ))

    override val board = store.data.map { it.toBoard() }.distinctUntilChanged()
    override val colorSettings = store.data.map {
        TokenColorSettings(it.color, it.recentColors.distinct().take(MAX_RECENT_COLORS))
    }.distinctUntilChanged()

    override suspend fun toggle(id: String) = mark { toggled(id) }
    override suspend fun setChecked(id: String, checked: Boolean) = mark { checked(id, checked) }

    private suspend fun mark(transform: TokenBoard.() -> TokenChange): TokenChange {
        var changed = false
        var completed = false
        val saved = store.updateData { current ->
            val result = current.toBoard().transform()
            changed = result.changed
            completed = result.completedByUser
            current.withBoard(result.board)
        }
        return TokenChange(saved.toBoard(), changed, completed)
    }

    override suspend fun resize(count: Int) {
        require(count in MIN_TOKENS..MAX_TOKENS)
        store.updateData { current ->
            val newIds = List((count - current.tokens.size).coerceAtLeast(NO_MARKS)) { StoredToken().id }
            current.withBoard(current.toBoard().resized(count, newIds))
        }
    }

    override suspend fun setColor(color: Int) {
        store.updateData { current ->
            current.copy(
                color = color,
                recentColors = recentColorsAfterConfirmation(current.recentColors, color),
                // History-only changes must not look like a change to the game board.
                revision = if (current.color == color) current.revision else current.revision + REVISION_STEP,
            )
        }
    }

    override suspend fun clear() {
        store.updateData { current -> current.withBoard(current.toBoard().cleared()) }
    }

    private fun TokensDocument.withBoard(board: TokenBoard): TokensDocument =
        if (board.revision == revision) this else copy(
            tokens = board.tokens.map { StoredToken(id = it.id, checked = it.isChecked) },
            revision = board.revision,
        )

    private fun TokensDocument.toBoard() = TokenBoard(tokens.map { Token(it.checked, color, it.id) }, color, revision)
}
