package presentation.tokens_screen

import presentation.state.BoardState
import presentation.state.StorageFailure
import presentation.tokens_screen.TokensReducer.boardLoaded
import presentation.tokens_screen.TokensReducer.boardObserved
import presentation.tokens_screen.TokensReducer.effectsChanged
import presentation.tokens_screen.TokensReducer.loadingStarted
import presentation.tokens_screen.TokensReducer.readFailed
import presentation.tokens_screen.TokensReducer.writeFailed
import presentation.tokens_screen.TokensReducer.writeStarted
import presentation.tokens_screen.TokensReducer.writeSucceeded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TokensReducerTest {
    private val board = BoardState(emptyList(), COLOR, REVISION)
    private val reinforcement = ReinforcementUiState(enabled = true, photoUri = PHOTO_URI)

    @Test fun loadedBoardClearsReadFailureButPreservesWriteFailure() {
        val original = TokensUiState(readFailure = true, writeFailure = true)
        val loaded = original.boardLoaded(board, reinforcement)
        assertEquals(board, loaded.board)
        assertEquals(reinforcement, loaded.reinforcement)
        assertFalse(loaded.loading)
        assertFalse(loaded.readFailure)
        assertTrue(loaded.writeFailure)
        assertNull(original.board)
    }

    @Test fun failedObservationKeepsPreviousBoardAndWriteStatus() {
        val loaded = TokensUiState().boardObserved(board, reinforcement, loading = false, readFailure = false)
        val failed = loaded.boardObserved(null, null, loading = false, readFailure = true)
        assertEquals(board, failed.board)
        assertEquals(reinforcement, failed.reinforcement)
        assertEquals(StorageFailure.READ, failed.error)
        assertTrue(failed.writeStarted().writeFailed().writeFailure)
        assertEquals(loaded, failed.boardObserved(board, reinforcement, loading = false, readFailure = false))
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
        assertTrue(original.loadingStarted().loading)
        assertTrue(original.readFailed().readFailure)
    }

    private companion object {
        const val COLOR = -65536
        const val REVISION = 7L
        const val CELEBRATION_ID = 1L
        const val PHOTO_URI = "saved-photo"
    }
}
