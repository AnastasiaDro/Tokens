package domain.models

import domain.repository.INITIAL_BOARD_REVISION
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.TokenBoard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class TokenBoardRulesTest {
    private fun board(vararg marks: Boolean) = TokenBoard(
        marks.mapIndexed { index, checked -> Token(checked, COLOR, "token-$index") },
        COLOR, INITIAL_BOARD_REVISION,
    )

    @Test fun completionRequiresANewUserMark() {
        val original = board(true, false)
        val id = original.tokens.last().id
        val result = original.toggled(id)
        assertTrue(result.changed)
        assertTrue(result.completedByUser)
        assertEquals(original.revision + REVISION_STEP, result.board.revision)
        assertFalse(original.completed)
        assertFalse(result.board.checked(id, true).changed)
        assertFalse(result.board.checked(id, true).completedByUser)
        assertFalse(result.board.toggled(id).completedByUser)
        assertEquals(original, original.toggled("missing").board)
        assertFalse(original.toggled("missing").changed)
        assertFalse(original.toggled("missing").completedByUser)
    }

    @Test fun clearPreservesIdsAndColorAndIsIdempotent() {
        val original = board(true, false)
        val cleared = original.cleared()
        assertTrue(cleared.tokens.none { it.isChecked })
        assertEquals(original.tokens.map { it.id }, cleared.tokens.map { it.id })
        assertEquals(COLOR, cleared.color)
        assertEquals(original.revision + REVISION_STEP, cleared.revision)
        assertEquals(cleared, cleared.cleared())
    }

    @Test fun resizeKeepsSurvivingIdsAndDoesNotCompletePartialBoard() {
        val original = board(false, true, true)
        val resized = original.resized(SHRUNK_COUNT)
        assertEquals(listOf(false, true), resized.tokens.map { it.isChecked })
        assertEquals(original.tokens.take(SHRUNK_COUNT).map { it.id }, resized.tokens.map { it.id })
        val expanded = resized.resized(EXPANDED_COUNT, listOf(NEW_ID))
        assertEquals(resized.tokens, expanded.tokens.take(SHRUNK_COUNT))
        assertEquals(Token(false, COLOR, NEW_ID), expanded.tokens.last())
        assertEquals(expanded, expanded.resized(EXPANDED_COUNT))
        assertTrue(board(true, true, true).resized(SHRUNK_COUNT).completed)
    }

    @Test fun invalidResizeFails() {
        val original = board(false)
        assertFailsWith<IllegalArgumentException> { original.resized(MAX_TOKEN_COUNT + EXTRA_TOKEN) }
        assertFailsWith<IllegalArgumentException> { original.resized(INVALID_COUNT) }
        assertFailsWith<IllegalArgumentException> { original.resized(EXPANDED_COUNT) }
    }

    private companion object {
        const val COLOR = -65536
        const val REVISION_STEP = 1L
        const val SHRUNK_COUNT = 2
        const val EXPANDED_COUNT = 3
        const val EXTRA_TOKEN = 1
        const val INVALID_COUNT = 0
        const val NEW_ID = "new-token"
    }
}
