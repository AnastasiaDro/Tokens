package presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.MAX_TOKEN_COUNT
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import presentation.settings_screen.*
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.tokens_screen.*
import presentation.tokens_screen.TokensReducer.boardLoaded
import presentation.tokens_screen.TokensReducer.writeFailed
import presentation.state.*

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenStateTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val tokens = FakeBoardRepository()
    private val effects = FakeEffectsRepository()
    private val reinforcement = FakeReinforcementRepository()
    private lateinit var source: TokensObservationSource
    private inline fun <reified T : ViewModel> track(value: T): T {
        val factory = viewModelFactory { initializer { value } }
        return ViewModelProvider.create(store, factory)[java.util.UUID.randomUUID().toString(), T::class]
    }

    private fun settingsViewModel() = track(SettingsViewModel(
        source.settingsSource, SettingsWriteDelegate(effects, reinforcement), RecordingSettingsNavigator(),
        CountDialogDelegate(SavedStateHandle(), tokens::resize), ColorDialogDelegate(tokens, SavedStateHandle()),
    ))

    @Before fun before() {
        Dispatchers.setMain(dispatcher)
        source = TokensObservationSource(tokens, effects, reinforcement, CoroutineScope(SupervisorJob() + dispatcher))
    }
    @After fun after() { store.clear(); source.close(); Dispatchers.resetMain() }

    @Test fun twoScreensAndLateSubscriberSeeSameSavedSettings() = runTest(dispatcher) {
        val board = track(TokensViewModel(tokens, source.tokensSource, RecordingTokensNavigator(), CountDialogDelegate(SavedStateHandle(), tokens::resize)))
        val settings = settingsViewModel()
        assertTrue(board.state.value.loading)
        runCurrent()
        board.onAction(TokensAction.SelectCountClicked)
        board.onAction(TokensAction.CountDialog(SelectTokensNumberAction.Select(SHRUNK_COUNT)))
        board.onAction(TokensAction.CountDialog(SelectTokensNumberAction.Confirm))
        runCurrent()
        assertEquals(null, board.countDialog.value)
        assertEquals(SHRUNK_COUNT, settings.state.value.tokens?.count)
        assertEquals(SHRUNK_COUNT, board.state.value.board?.count)
        reinforcement.setPhotoUri(PHOTO_URI)
        settings.onAction(SettingsAction.ReinforcementChanged(true))
        settings.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        val late = settingsViewModel()
        // No dispatcher advancement: the constructor must use the already loaded snapshot.
        assertEquals(settings.state.value, late.state.value)
        assertEquals(PHOTO_URI, board.state.value.reinforcement?.photoUri)
        assertTrue(board.state.value.reinforcement?.enabled == true)
    }

    @Test fun boardPreloadsSettingsAndClosingViewModelsDoesNotDiscardSnapshot() = runTest(dispatcher) {
        val board = track(TokensViewModel(tokens, source.tokensSource, RecordingTokensNavigator(), CountDialogDelegate(SavedStateHandle(), tokens::resize)))
        effects.setAnimation(false)
        reinforcement.setEnabled(true)
        runCurrent()
        assertFalse(board.state.value.loading)

        val first = settingsViewModel()
        assertFalse(first.state.value.loading)
        assertFalse(first.state.value.effects!!.animation)
        assertTrue(first.state.value.effects!!.sound)
        assertTrue(first.state.value.reinforcement!!.enabled)

        store.clear()
        effects.setSound(false)
        runCurrent()
        val reopened = settingsViewModel()
        assertFalse(reopened.state.value.loading)
        assertFalse(reopened.state.value.effects!!.sound)
        assertTrue(reopened.state.value.reinforcement!!.enabled)
    }

    @Test fun cachedSnapshotWithReadFailureIsImmediatelyVisibleButNotEditable() = runTest(dispatcher) {
        runCurrent()
        val cached = source.state.value.snapshot!!
        effects.failRead = true
        runCurrent()
        val settings = settingsViewModel()
        assertEquals(cached.effects, settings.state.value.effects)
        assertTrue(settings.state.value.readFailure)
        settings.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        assertEquals(FakeBoardRepository.NO_WRITES, effects.writeAttempts)
        effects.failRead = false
        settings.onAction(SettingsAction.RetryClicked)
        assertTrue(settings.state.value.loading)
        assertTrue(settings.state.value.readFailure)
        assertEquals(cached.effects, settings.state.value.effects)
        runCurrent()
        assertFalse(settings.state.value.readFailure)
        assertFalse(settings.state.value.loading)
    }

    @Test fun readFailureIsNotAnEmptyBoardAndCanRetry() = runTest(dispatcher) {
        tokens.failRead = true
        val vm = track(TokensViewModel(tokens, source.tokensSource, RecordingTokensNavigator(), CountDialogDelegate(SavedStateHandle(), tokens::resize)))
        runCurrent()
        assertNull(vm.state.value.board)
        assertEquals(StorageFailure.READ, vm.state.value.error)
        tokens.failRead = false
        vm.onAction(TokensAction.RetryClicked)
        runCurrent()
        assertEquals(FakeBoardRepository.BOARD_SIZE, vm.state.value.board?.count)
        assertNull(vm.state.value.error)
    }

    @Test fun failedSettingsWriteKeepsSavedValueAndRetries() = runTest(dispatcher) {
        val vm = settingsViewModel()
        runCurrent()
        effects.failWrite = true
        vm.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        assertTrue(vm.state.value.effects!!.sound)
        assertEquals(StorageFailure.WRITE, vm.state.value.error)
        effects.failWrite = false
        vm.onAction(SettingsAction.RetryClicked)
        runCurrent()
        assertFalse(vm.state.value.effects!!.sound)
        assertNull(vm.state.value.error)
    }

    @Test fun countDialogOnlyCompletesAfterSuccessfulWrite() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        tokens.beforeWrite = { gate.await() }
        val vm = settingsViewModel()
        runCurrent()
        vm.onAction(SettingsAction.SelectCountClicked)
        vm.onAction(SettingsAction.CountDialog(SelectTokensNumberAction.Select(SHRUNK_COUNT)))
        vm.onAction(SettingsAction.CountDialog(SelectTokensNumberAction.Confirm))
        runCurrent()
        assertEquals(SaveState.SAVING, vm.countDialog.value?.save)
        tokens.failWrite = true
        gate.complete(Unit)
        runCurrent()
        assertEquals(SaveState.ERROR, vm.countDialog.value?.save)
        assertEquals(FakeBoardRepository.BOARD_SIZE, tokens.values.value.count)
        tokens.failWrite = false
        vm.onAction(SettingsAction.CountDialog(SelectTokensNumberAction.Confirm))
        runCurrent()
        assertEquals(null, vm.countDialog.value)
        assertEquals(SHRUNK_COUNT, tokens.values.value.count)
    }

    @Test fun localColorOnlyCompletesAfterWrite() = runTest(dispatcher) {
        val vm = settingsViewModel()
        runCurrent()
        vm.onAction(SettingsAction.SelectColorClicked)
        runCurrent()
        tokens.failWrite = true
        vm.onAction(SettingsAction.ColorDialog(ColorAction.Select(COLOR)))
        vm.onAction(SettingsAction.ColorDialog(ColorAction.Confirm))
        runCurrent()
        assertEquals(SaveState.ERROR, vm.colorDialog.value?.save)
        assertEquals(COLOR, vm.colorDialog.value?.color)
        assertEquals(FakeBoardRepository.COLOR, tokens.values.value.color)
        tokens.failWrite = false
        vm.onAction(SettingsAction.ColorDialog(ColorAction.Confirm))
        runCurrent()
        assertNull(vm.colorDialog.value)
        assertEquals(COLOR, vm.state.value.tokens?.color)
    }

    @Test fun reducersPreserveSavedDataOnFailureWithoutMutatingOldState() = runTest(dispatcher) {
        runCurrent()
        val initial = TokensUiState()
        val snapshot = requireNotNull(source.tokensSource.current().snapshot)
        val loaded = initial.boardLoaded(snapshot.board.toState(), snapshot.reinforcement)
        val failed = loaded.writeFailed()
        assertNull(initial.board)
        assertEquals(loaded.board, failed.board)
        assertNull(loaded.error)
        val settings = SettingsUiState().observed(source.settingsSource.current())
        assertEquals(settings.tokens, settings.writeFailed().tokens)
    }

    @Test fun readRecoveryRetriesFailedSettingsWriteOnceAndKeepsObserving() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        val vm = settingsViewModel()
        runCurrent()

        vm.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        effects.failRead = true
        runCurrent()
        assertTrue(vm.state.value.readFailure)
        assertTrue(vm.state.value.saving)

        effects.failWrite = true
        gate.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.readFailure)
        assertTrue(vm.state.value.writeFailure)
        assertEquals(StorageFailure.READ, vm.state.value.error)

        effects.beforeWrite = {}
        effects.failRead = false
        effects.failWrite = false
        vm.onAction(SettingsAction.RetryClicked)
        runCurrent()

        assertFalse(effects.values.value.sound)
        assertFalse(vm.state.value.effects!!.sound)
        assertFalse(vm.state.value.readFailure)
        assertFalse(vm.state.value.writeFailure)
        assertEquals(EXPECTED_RETRY_ATTEMPTS, effects.writeAttempts)
        assertEquals(EXPECTED_SUCCESSFUL_WRITES, effects.successfulWrites)

        effects.setAnimation(false)
        runCurrent()
        assertFalse(vm.state.value.effects!!.animation)
    }

    @Test fun readRetryDoesNotDuplicateWriteStillInProgress() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        val vm = settingsViewModel()
        runCurrent()

        vm.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        effects.failRead = true
        runCurrent()
        effects.failRead = false
        vm.onAction(SettingsAction.RetryClicked)
        runCurrent()

        gate.complete(Unit)
        runCurrent()
        assertFalse(effects.values.value.sound)
        assertFalse(vm.state.value.effects!!.sound)
        assertEquals(EXPECTED_SINGLE_ATTEMPT, effects.writeAttempts)
        assertEquals(EXPECTED_SUCCESSFUL_WRITES, effects.successfulWrites)
    }

    private companion object {
        const val SHRUNK_COUNT = 1
        const val COLOR = -65536
        const val PHOTO_URI = "content://test/photo"
        const val EXPECTED_SINGLE_ATTEMPT = 1
        const val EXPECTED_RETRY_ATTEMPTS = 2
        const val EXPECTED_SUCCESSFUL_WRITES = 1
    }
}
