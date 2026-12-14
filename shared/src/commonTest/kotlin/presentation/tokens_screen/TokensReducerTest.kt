package presentation.tokens_screen

import domain.repository.EffectsSettings
import domain.repository.TokenBoard
import presentation.state.StorageFailure
import presentation.state.toState
import presentation.tokens_screen.TokensReducer.effectsChanged
import presentation.tokens_screen.TokensReducer.observed
import presentation.tokens_screen.TokensReducer.writeFailed
import presentation.tokens_screen.TokensReducer.writeStarted
import presentation.tokens_screen.TokensReducer.writeSucceeded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TokensReducerTest {
    private val storedBoard = TokenBoard(emptyList(), COLOR, REVISION)
    private val board = storedBoard.toState()
    private val reinforcement = ReinforcementUiState(enabled = true, photoUri = PHOTO_URI)
    private val available = TokensObservation(
        TokensSnapshot(storedBoard, EffectsSettings(), reinforcement),
        loading = false,
    )

    @Test fun loadedBoardClearsReadFailureButPreservesWriteFailure() {
        val original = TokensUiState(readFailure = true, writeFailure = true)
        val loaded = original.observed(available)
        assertEquals(board, loaded.board)
        assertEquals(reinforcement, loaded.reinforcement)
        assertFalse(loaded.loading)
        assertFalse(loaded.readFailure)
        assertTrue(loaded.writeFailure)
        assertNull(original.board)
    }

    @Test fun loadingFailureAndRetryPreservePreviousBoardAndWriteStatus() {
        val initial = TokensUiState(writeFailure = true)
        assertEquals(initial, initial.observed(TokensObservation()))
        assertNull(initial.board)
        assertTrue(initial.loading)
        val loaded = initial.observed(available)
        val failed = loaded.observed(TokensObservation(loading = false, readFailure = true))
        assertEquals(board, failed.board)
        assertEquals(reinforcement, failed.reinforcement)
        assertEquals(StorageFailure.READ, failed.error)
        assertTrue(failed.writeFailure)
        assertTrue(failed.writeStarted().writeFailed().writeFailure)
        val retrying = failed.observed(available.copy(loading = true, readFailure = true))
        assertEquals(failed.copy(loading = true), retrying)
        assertEquals(loaded, retrying.observed(available))
        assertFalse(failed.loading)
        assertFalse(loaded.readFailure)
    }

    @Test fun writeAndEffectTransitionsPreserveOtherState() {
        val original = TokensUiState(board = board, loading = false, readFailure = true)
        val saving = original.writeStarted()
        assertTrue(saving.saving)
        assertTrue(saving.readFailure)
        assertEquals(StorageFailure.READ, saving.writeFailed().error)
        assertEquals(original, saving.writeSucceeded())
        val win = WinEffectsState(true, true, CELEBRATION_ID)
        assertEquals(win, original.effectsChanged(win).effects)
        assertEquals(board, original.effectsChanged(win).board)
    }

    private companion object {
        const val COLOR = -65536
        const val REVISION = 7L
        const val CELEBRATION_ID = 1L
        const val PHOTO_URI = "saved-photo"
    }
}
