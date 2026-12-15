package presentation.settings_screen

import androidx.lifecycle.SavedStateHandle
import domain.models.TokenColorSettings
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import presentation.settings_screen.ColorAction.Cancel
import presentation.settings_screen.ColorAction.Confirm
import presentation.settings_screen.ColorAction.RetryRead
import presentation.settings_screen.ColorAction.Select
import presentation.settings_screen.ColorReducer.loaded
import presentation.state.SaveState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ColorDialogTest {
    @Test
    fun retryAfterFirstReadErrorStartsOnlyOneCollection() = verify {
        settings.value = null
        val dialog = open()
        advance()
        assertTrue(dialog.current.readError)
        assertNull(dialog.current.color)
        dialog.onAction(Confirm)
        settings.value = TokenColorSettings(DARK_COLOR)
        dialog.onAction(RetryRead)
        dialog.onAction(RetryRead)
        advance()
        assertEquals(READS_AFTER_RETRY, reads)
        assertEquals(ACTIVE_READER, activeReaders)
        assertEquals(DARK_COLOR, dialog.current.color)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun laterSettingsUpdateHistoryAndKeepTheExistingDraft() = verify {
        val dialog = open()
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        val original = dialog.current
        val update = TokenColorSettings(EXTERNAL_COLOR, listOf(EXTERNAL_COLOR))
        settings.value = update
        advance()
        assertEquals(original.loaded(update), dialog.current)
        assertEquals(DRAFT_COLOR, dialog.current.color)
        assertEquals(listOf(EXTERNAL_COLOR), dialog.current.recentColors)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun pendingConfirmationBlocksEditingAndCancellationAndCanRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        performWrite = { gate.await(); error("Expected write failure") }
        val dialog = open()
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        dialog.onAction(Confirm)
        dialog.onAction(Confirm)
        dialog.onAction(Cancel)
        dialog.onAction(Select(EXTERNAL_COLOR))
        advance()
        assertEquals(listOf(DRAFT_COLOR), writes)
        assertEquals(DRAFT_COLOR, dialog.current.color)
        assertEquals(SaveState.SAVING, dialog.current.save)
        gate.complete(Unit)
        advance()
        assertEquals(SaveState.ERROR, dialog.current.save)
        assertEquals(DRAFT_COLOR, dialog.current.color)
        performWrite = {}
        dialog.onAction(Confirm)
        advance()
        assertEquals(listOf(DRAFT_COLOR, DRAFT_COLOR), writes)
        assertNull(dialog.delegate.state.value)
        assertEquals(NO_READERS, activeReaders)
    }

    @Test
    fun restoredPendingDraftWaitsForReadAndCompletedDraftDoesNotWriteAgain() = verify {
        val handle = SavedStateHandle()
        val owner = CoroutineScope(background.coroutineContext + Job())
        val dialog = open(handle, owner)
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        performWrite = { CompletableDeferred<Unit>().await() }
        dialog.onAction(Confirm)
        advance()
        owner.cancel()
        performWrite = {}
        val restoredHandle = copy(handle)
        val restored = restore(restoredHandle)
        restored.onAction(Confirm)
        assertFalse(restored.current.editable)
        advance()
        assertEquals(DRAFT_COLOR, restored.current.color)
        assertEquals(SaveState.IDLE, restored.current.save)
        assertEquals(listOf(DRAFT_COLOR), writes)
        restored.onAction(Confirm)
        advance()
        val completed = restore(copy(restoredHandle))
        completed.onAction(Confirm)
        advance()
        assertNull(completed.delegate.state.value)
        assertEquals(listOf(DRAFT_COLOR, DRAFT_COLOR), writes)
    }

    @Test fun cancelStopsReadingAndNextOpeningUsesLatestColor() = verify {
        val dialog = open()
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        dialog.onAction(Cancel)
        settings.value = TokenColorSettings(EXTERNAL_COLOR)
        dialog.delegate.open(background)
        advance()
        assertEquals(EXTERNAL_COLOR, dialog.current.color)
        assertEquals(ACTIVE_READER, activeReaders)
        assertTrue(writes.isEmpty())
    }

    private fun verify(block: Fixture.() -> Unit) = runTest { Fixture(this).block() }

    private class Fixture(private val scope: TestScope) {
        val background get() = scope.backgroundScope
        val settings = MutableStateFlow<TokenColorSettings?>(TokenColorSettings(DARK_COLOR))
        val writes = mutableListOf<Int>()
        var reads = NO_READERS
            private set
        var activeReaders = NO_READERS
            private set
        var performWrite: suspend () -> Unit = {}

        private val tokens = object : TokenBoardRepository {
            override val board get() = error("Unused")
            override val colorSettings = flow {
                reads++
                activeReaders++
                try {
                    settings.collect { emit(it ?: error("Expected read failure")) }
                } finally {
                    activeReaders--
                }
            }
            override suspend fun toggle(id: String) = error("Unused")
            override suspend fun setChecked(id: String, checked: Boolean) = error("Unused")
            override suspend fun resize(count: Int) = error("Unused")
            override suspend fun clear() = error("Unused")
            override suspend fun setColor(color: Int) {
                writes += color
                performWrite()
            }
        }

        fun open(handle: SavedStateHandle = SavedStateHandle(), owner: CoroutineScope = background): Dialog {
            val delegate = ColorDialogDelegate(tokens, handle).also { it.open(owner) }
            return Dialog(delegate, owner)
        }

        fun restore(handle: SavedStateHandle): Dialog =
            Dialog(ColorDialogDelegate(tokens, handle).also { it.restore(background) }, background)

        fun advance() = scope.runCurrent()
    }

    private class Dialog(val delegate: ColorDialogDelegate, private val owner: CoroutineScope) {
        val current get() = requireNotNull(delegate.state.value)
        fun onAction(action: ColorAction) = delegate.onAction(owner, action)
    }

    private companion object {
        const val DARK_COLOR = 0xFF1D0A16.toInt()
        const val DRAFT_COLOR = 0xFF316C47.toInt()
        const val EXTERNAL_COLOR = 0xFFB16322.toInt()
        const val NO_READERS = 0
        const val ACTIVE_READER = 1
        const val READS_AFTER_RETRY = 2

        fun copy(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
    }
}
