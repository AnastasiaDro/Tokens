package presentation.tokens_screen

import androidx.lifecycle.SavedStateHandle
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import presentation.state.SaveState
import presentation.tokens_screen.SelectTokensNumberAction.Cancel
import presentation.tokens_screen.SelectTokensNumberAction.Confirm
import presentation.tokens_screen.SelectTokensNumberAction.Select
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CountDialogTest {
    @Test
    fun openingClampsOutOfRangeCounts() = verify {
        assertEquals(MAX_TOKEN_COUNT, open(count = MAX_TOKEN_COUNT + COUNT_STEP).state.value?.count)
        assertEquals(MIN_TOKEN_COUNT, open(count = MIN_TOKEN_COUNT - COUNT_STEP).state.value?.count)
    }

    @Test
    fun acceptsBothBoundariesWithoutWritingAndRejectsOutOfRangeValues() = verify {
        val dialog = open()
        dialog.onAction(Select(MIN_TOKEN_COUNT))
        dialog.onAction(Select(MIN_TOKEN_COUNT - COUNT_STEP))
        assertEquals(MIN_TOKEN_COUNT, dialog.state.value?.count)
        dialog.onAction(Select(MAX_TOKEN_COUNT))
        dialog.onAction(Select(MAX_TOKEN_COUNT + COUNT_STEP))
        dialog.open(INITIAL_COUNT)
        assertEquals(MAX_TOKEN_COUNT, dialog.state.value?.count)
        runCurrent()
        assertTrue(attempts.isEmpty())
    }

    @Test
    fun delayedWriteAcceptsOnlyOneConfirmAndBlocksCancelUntilRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        write = { gate.await(); error("Expected write failure") }
        val dialog = open()
        dialog.onAction(Select(DRAFT_COUNT))
        dialog.onAction(Confirm)
        dialog.onAction(Confirm)
        dialog.onAction(Select(MIN_TOKEN_COUNT))
        dialog.onAction(Cancel)
        assertEquals(SaveState.SAVING, dialog.state.value?.save)
        runCurrent()
        assertEquals(listOf(DRAFT_COUNT), attempts)

        gate.complete(Unit)
        runCurrent()
        assertEquals(SaveState.ERROR, dialog.state.value?.save)
        assertEquals(DRAFT_COUNT, dialog.state.value?.count)
        write = {}
        dialog.onAction(Confirm)
        assertTrue(dialog.state.value?.reserveErrorSpace == true)
        runCurrent()
        assertEquals(listOf(DRAFT_COUNT, DRAFT_COUNT), attempts)
        assertEquals(null, dialog.state.value)
    }

    @Test
    fun clearingOwnerCancelsWriteAndRestoresEditableDraftWithoutRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        var ended = false
        write = {
            try { gate.await() } finally { ended = true }
        }
        val owner = CoroutineScope(backgroundScope.coroutineContext + Job())
        val handle = SavedStateHandle()
        val dialog = open(handle, owner)
        dialog.onAction(Select(DRAFT_COUNT))
        dialog.onAction(Confirm)
        runCurrent()
        owner.cancel()
        runCurrent()
        assertTrue(ended)
        assertFalse(gate.isCompleted)
        val restored = make(copy(handle))
        runCurrent()
        assertEquals(DRAFT_COUNT, restored.state.value?.count)
        assertEquals(SaveState.IDLE, restored.state.value?.save)
        assertTrue(restored.state.value?.editable == true)
        assertEquals(listOf(DRAFT_COUNT), attempts)
    }

    @Test
    fun completedWriteRestoresAsSavedAndNewEntryUsesCurrentCount() = verify {
        val handle = SavedStateHandle()
        val dialog = open(handle)
        dialog.onAction(Select(DRAFT_COUNT))
        dialog.onAction(Confirm)
        runCurrent()
        val restored = make(copy(handle))
        restored.onAction(Confirm)
        runCurrent()
        assertEquals(null, restored.state.value)
        assertEquals(listOf(DRAFT_COUNT), attempts)

        val fresh = open(count = DRAFT_COUNT)
        assertEquals(DRAFT_COUNT, fresh.state.value?.count)
        fresh.onAction(Cancel)
        assertEquals(null, fresh.state.value)
        fresh.open(INITIAL_COUNT)
        assertEquals(INITIAL_COUNT, fresh.state.value?.count)
    }

    private fun verify(block: suspend Fixture.() -> Unit) = runTest { Fixture(this).block() }

    private class Fixture(private val scope: TestScope) {
        val backgroundScope get() = scope.backgroundScope
        val attempts = mutableListOf<Int>()
        var write: suspend () -> Unit = {}

        fun make(handle: SavedStateHandle) = CountDialogDelegate(handle) {
            attempts += it
            write()
        }

        fun open(handle: SavedStateHandle = SavedStateHandle(), owner: CoroutineScope = scope,
                 count: Int = INITIAL_COUNT): Dialog {
            val delegate = make(handle).also { it.open(count) }
            return Dialog(delegate, owner)
        }

        fun CountDialogDelegate.onAction(action: SelectTokensNumberAction) = onAction(scope, action)
        fun runCurrent() = scope.runCurrent()
    }

    private class Dialog(private val delegate: CountDialogDelegate, private val scope: CoroutineScope) {
        val state get() = delegate.state
        fun open(count: Int) = delegate.open(count)
        fun onAction(action: SelectTokensNumberAction) = delegate.onAction(scope, action)
    }

    private companion object {
        const val INITIAL_COUNT = 5
        const val DRAFT_COUNT = 7
        const val COUNT_STEP = 1

        fun copy(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
    }
}
