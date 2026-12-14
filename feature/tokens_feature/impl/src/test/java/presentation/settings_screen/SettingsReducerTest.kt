package presentation.settings_screen

import domain.repository.EffectsSettings
import org.junit.Assert.*
import org.junit.Test
import presentation.FakeBoardRepository
import presentation.tokens_screen.ReinforcementUiState
import presentation.settings_screen.SettingsReducer.snapshotLoaded
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.settings_screen.SettingsReducer.writeStarted
import presentation.settings_screen.SettingsReducer.writeSucceeded

class SettingsReducerTest {
    private val board = FakeBoardRepository().values.value
    private val snapshot = SettingsSnapshot(TokenSettingsState(board.count, board.color),
        EffectsSettings(), ReinforcementUiState(enabled = true, photoUri = null))
    private val ready = SettingsUiState().snapshotLoaded(snapshot)

    @Test fun loadedSnapshotDoesNotMutateOriginalAndKeepsWriteFailure() {
        val original = SettingsUiState(readFailure = true, writeFailure = true)
        val result = original.snapshotLoaded(snapshot)
        assertEquals(snapshot.tokens, result.tokens)
        assertEquals(snapshot.reinforcement, result.reinforcement)
        assertFalse(result.loading)
        assertFalse(result.readFailure)
        assertTrue(result.writeFailure)
        assertNull(original.tokens)
        assertTrue(original.loading)
        assertTrue(original.readFailure)
    }

    @Test fun observedSnapshotUsesSourceReadFlagsWithoutClearingWriteFailure() {
        val original = SettingsUiState(writeFailure = true)
        val observation = SettingsObservation(snapshot, loading = true, readFailure = true)
        val result = original.observed(observation)
        assertEquals(snapshot.tokens, result.tokens)
        assertTrue(result.loading)
        assertTrue(result.readFailure)
        assertTrue(result.writeFailure)
        assertNull(original.tokens)
        val recovered = result.observed(SettingsObservation(snapshot, loading = false))
        assertFalse(recovered.loading)
        assertFalse(recovered.readFailure)
        assertTrue(recovered.writeFailure)
    }

    @Test fun missingSnapshotDoesNotErasePreviouslyLoadedData() {
        val result = ready.observed(SettingsObservation(loading = false, readFailure = true))
        assertEquals(ready.tokens, result.tokens)
        assertEquals(ready.reinforcement, result.reinforcement)
        assertTrue(result.readFailure)
        assertFalse(ready.readFailure)
    }

    @Test fun loadingAndReadFailurePreserveSavedDataAndWriteStatus() {
        val original = ready.copy(saving = true, writeFailure = true)
        val initial = SettingsUiState()
        assertEquals(initial, initial.observed(SettingsObservation()))
        val failed = original.observed(SettingsObservation(loading = false, readFailure = true))
        assertEquals(original.copy(readFailure = true), failed)
        val retrying = failed.observed(SettingsObservation(snapshot, loading = true, readFailure = true))
        assertEquals(failed.copy(loading = true), retrying)
        assertEquals(original, retrying.observed(SettingsObservation(snapshot, loading = false)))
        assertFalse(original.loading)
        assertFalse(original.readFailure)
    }

    @Test fun writeTransitionsChangeOnlyWriteStatusAndPreserveReadFailure() {
        val original = ready.copy(readFailure = true, writeFailure = true)
        val started = original.writeStarted()
        assertEquals(original.copy(saving = true, writeFailure = false), started)
        val failed = started.writeFailed()
        assertEquals(original, failed)
        val saved = failed.writeStarted().writeSucceeded()
        assertEquals(original.copy(writeFailure = false), saved)
        assertTrue(original.writeFailure)
        assertFalse(original.saving)
    }

}
