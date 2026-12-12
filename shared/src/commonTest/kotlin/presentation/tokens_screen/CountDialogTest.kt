package presentation.tokens_screen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import presentation.SelectTokensNumberAlertData
import presentation.state.SaveState
import presentation.tokens_screen.SelectTokensNumberAction.Cancel
import presentation.tokens_screen.SelectTokensNumberAction.Confirm
import presentation.tokens_screen.SelectTokensNumberAction.Select
import presentation.tokens_screen.SelectTokensNumberReducer.initialized
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CountDialogTest {
    @Test
    fun reducerClampsRestoredDraftWithoutChangingInput() {
        val original = SelectTokensNumberUiState(count = MAX_TOKEN_COUNT)
        val bounded = original.initialized(SelectTokensNumberAlertData(MIN_TOKEN_COUNT, DRAFT_COUNT, INITIAL_COUNT))
        assertEquals(MAX_TOKEN_COUNT, original.count)
        assertEquals(DRAFT_COUNT, bounded.count)
    }

    @Test
    fun acceptsBothBoundariesWithoutWritingAndRejectsOutOfRangeValues() = verify {
        val dialog = open()
        dialog.onAction(Select(MIN_TOKEN_COUNT))
        dialog.onAction(Select(MIN_TOKEN_COUNT - COUNT_STEP))
        assertEquals(MIN_TOKEN_COUNT, dialog.state.value.count)
        dialog.onAction(Select(MAX_TOKEN_COUNT))
        dialog.onAction(Select(MAX_TOKEN_COUNT + COUNT_STEP))
        dialog.initialize(args(INITIAL_COUNT))
        assertEquals(MAX_TOKEN_COUNT, dialog.state.value.count)
        runCurrent()
        assertTrue(attempts.isEmpty())
    }

    @Test
    fun delayedWriteAcceptsOnlyOneConfirmAndBlocksCancelUntilRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        write = { gate.await(); error("Expected write failure") }
        val dialog = open()
        val cancellations = mutableListOf<Unit>()
        dialog.navigator.bind { cancellations += Unit }.use {
            dialog.onAction(Select(DRAFT_COUNT))
            dialog.onAction(Confirm)
            dialog.onAction(Confirm)
            dialog.onAction(Select(MIN_TOKEN_COUNT))
            dialog.onAction(Cancel)
            assertEquals(SaveState.SAVING, dialog.state.value.save)
            assertTrue(cancellations.isEmpty())
            runCurrent()
            assertEquals(listOf(DRAFT_COUNT), attempts)

            gate.complete(Unit)
            runCurrent()
            assertEquals(SaveState.ERROR, dialog.state.value.save)
            assertTrue(dialog.state.value.editable)
            assertEquals(DRAFT_COUNT, dialog.state.value.count)
            write = {}
            dialog.onAction(Confirm)
            assertTrue(dialog.state.value.reserveErrorSpace)
            runCurrent()
            assertEquals(listOf(DRAFT_COUNT, DRAFT_COUNT), attempts)
            assertEquals(SaveState.SAVED, dialog.state.value.save)
        }
    }

    @Test
    fun clearingOwnerCancelsWriteAndRestoresEditableDraftWithoutRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        var ended = false
        write = {
            try { gate.await() } finally { ended = true }
        }
        val owner = ViewModelStore()
        val handle = SavedStateHandle()
        val dialog = open(handle, owner)
        dialog.onAction(Select(DRAFT_COUNT))
        dialog.onAction(Confirm)
        runCurrent()
        owner.clear()
        runCurrent()
        assertTrue(ended)
        assertFalse(gate.isCompleted)
        val restored = open(copy(handle))
        runCurrent()
        assertEquals(DRAFT_COUNT, restored.state.value.count)
        assertEquals(SaveState.IDLE, restored.state.value.save)
        assertTrue(restored.state.value.editable)
        assertEquals(listOf(DRAFT_COUNT), attempts)
    }

    @Test
    fun completedWriteRestoresAsSavedAndNewEntryUsesCurrentCount() = verify {
        val handle = SavedStateHandle()
        val dialog = open(handle)
        dialog.onAction(Select(DRAFT_COUNT))
        dialog.onAction(Confirm)
        runCurrent()
        val restored = open(copy(handle))
        restored.onAction(Confirm)
        runCurrent()
        assertEquals(SaveState.SAVED, restored.state.value.save)
        assertFalse(restored.state.value.editable)
        assertEquals(listOf(DRAFT_COUNT), attempts)

        val fresh = open(count = DRAFT_COUNT)
        val cancellations = mutableListOf<Unit>()
        fresh.navigator.bind { cancellations += Unit }.use { fresh.onAction(Cancel) }
        assertEquals(listOf(Unit), cancellations)
        assertEquals(DRAFT_COUNT, fresh.state.value.count)
        assertEquals(SaveState.IDLE, fresh.state.value.save)
    }

    private fun verify(block: suspend Fixture.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val fixture = Fixture(this)
        try {
            fixture.block()
        } finally {
            fixture.clear()
            Dispatchers.resetMain()
        }
    }

    private class Fixture(private val scope: TestScope) {
        private val stores = mutableSetOf<ViewModelStore>()
        val attempts = mutableListOf<Int>()
        var write: suspend () -> Unit = {}

        private val tokens = object : TokenBoardRepository {
            override val board get() = error("Unused")
            override val colorSettings get() = error("Unused")
            override suspend fun toggle(id: String) = error("Unused")
            override suspend fun setChecked(id: String, checked: Boolean) = error("Unused")
            override suspend fun setColor(color: Int) = error("Unused")
            override suspend fun clear() = error("Unused")
            override suspend fun resize(count: Int) {
                attempts += count
                write()
            }
        }

        fun open(handle: SavedStateHandle = SavedStateHandle(), store: ViewModelStore = ViewModelStore(),
                 count: Int = INITIAL_COUNT): SelectTokensNumberViewModel {
            stores += store
            val factory = viewModelFactory {
                initializer { SelectTokensNumberViewModel(tokens, handle, SelectTokensNumberNavigator()) }
            }
            return ViewModelProvider.create(store, factory)[SelectTokensNumberViewModel::class]
                .also { it.initialize(args(count)) }
        }

        fun runCurrent() = scope.runCurrent()
        fun clear() { stores.forEach { it.clear() } }
    }

    private companion object {
        const val INITIAL_COUNT = 5
        const val DRAFT_COUNT = 7
        const val COUNT_STEP = 1

        fun args(count: Int) = SelectTokensNumberAlertData(MIN_TOKEN_COUNT, MAX_TOKEN_COUNT, count)
        fun copy(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
    }
}
