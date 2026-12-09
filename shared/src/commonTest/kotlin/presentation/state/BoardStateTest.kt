package presentation.state

import domain.models.Token
import domain.repository.TokenBoard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoardStateTest {
    @Test
    fun mapsSavedBoardToStablePresentationState() {
        val board = TokenBoard(
            tokens = listOf(
                Token(isChecked = true, checkedColor = PREVIOUS_COLOR, id = FIRST_ID),
                Token(isChecked = false, checkedColor = PREVIOUS_COLOR, id = SECOND_ID),
            ),
            color = CURRENT_COLOR,
            revision = SAVED_REVISION,
        )

        val state = board.toState()

        assertEquals(BOARD_SIZE, state.count)
        assertEquals(CURRENT_COLOR, state.color)
        assertEquals(SAVED_REVISION, state.revision)
        assertEquals(listOf(FIRST_ID, SECOND_ID), state.tokens.map { it.id })
        assertTrue(state.tokens.first().checked)
        assertFalse(state.tokens.last().checked)
        assertTrue(state.tokens.all { it.shape == TokenShape.CIRCLE && it.color == CURRENT_COLOR })
        assertEquals(state, board.toState())
    }

    private companion object {
        const val BOARD_SIZE = 2
        const val PREVIOUS_COLOR = -16711936
        const val CURRENT_COLOR = -65536
        const val SAVED_REVISION = 7L
        const val FIRST_ID = "first"
        const val SECOND_ID = "second"
    }
}
