package presentation.settings_screen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import domain.models.TokenColorSettings
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
        assertTrue(dialog.state.value.readError)
        assertNull(dialog.state.value.color)
        dialog.onAction(Confirm)
        settings.value = TokenColorSettings(DARK_COLOR)
        dialog.onAction(RetryRead)
        dialog.onAction(RetryRead)
        advance()
        assertEquals(READS_AFTER_RETRY, reads)
        assertEquals(ACTIVE_READER, activeReaders)
        assertEquals(DARK_COLOR, dialog.state.value.color)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun laterSettingsUpdateHistoryAndKeepTheExistingDraft() = verify {
        val dialog = open()
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        val original = dialog.state.value
        val update = TokenColorSettings(EXTERNAL_COLOR, listOf(EXTERNAL_COLOR))
        settings.value = update
        advance()
        assertEquals(original.loaded(update), dialog.state.value)
        assertEquals(DRAFT_COLOR, dialog.state.value.color)
        assertEquals(listOf(EXTERNAL_COLOR), dialog.state.value.recentColors)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun pendingConfirmationBlocksEditingAndCancellationAndCanRetry() = verify {
        val gate = CompletableDeferred<Unit>()
        performWrite = { gate.await(); error("Expected write failure") }
        val dialog = open()
        val cancellations = mutableListOf<Unit>()
        dialog.navigator.bind { cancellations += Unit }.use {
            advance()
            dialog.onAction(Select(DRAFT_COLOR))
            dialog.onAction(Confirm)
            dialog.onAction(Confirm)
            dialog.onAction(Cancel)
            dialog.onAction(Select(EXTERNAL_COLOR))
            advance()
            assertEquals(listOf(DRAFT_COLOR), writes)
            assertEquals(DRAFT_COLOR, dialog.state.value.color)
            assertTrue(cancellations.isEmpty())
            gate.complete(Unit)
            advance()
            assertEquals(SaveState.ERROR, dialog.state.value.save)
            assertEquals(DRAFT_COLOR, dialog.state.value.color)
            performWrite = {}
            dialog.onAction(Confirm)
            advance()
            assertEquals(listOf(DRAFT_COLOR, DRAFT_COLOR), writes)
            assertEquals(SaveState.SAVED, dialog.state.value.save)
        }
    }

    @Test
    fun restoredPendingDraftWaitsForReadAndCompletedDraftDoesNotWriteAgain() = verify {
        val handle = SavedStateHandle()
        val owner = ViewModelStore()
        val dialog = open(handle, owner)
        advance()
        dialog.onAction(Select(DRAFT_COLOR))
        performWrite = { CompletableDeferred<Unit>().await() }
        dialog.onAction(Confirm)
        advance()
        owner.clear()
        performWrite = {}
        val restoredHandle = copy(handle)
        val restored = open(restoredHandle)
        restored.onAction(Confirm)
        assertFalse(restored.state.value.editable)
        advance()
        assertEquals(DRAFT_COLOR, restored.state.value.color)
        assertEquals(SaveState.IDLE, restored.state.value.save)
        assertEquals(listOf(DRAFT_COLOR), writes)
        restored.onAction(Confirm)
        advance()
        val completed = open(copy(restoredHandle))
        completed.onAction(Confirm)
        advance()
        assertEquals(SaveState.SAVED, completed.state.value.save)
        assertEquals(listOf(DRAFT_COLOR, DRAFT_COLOR), writes)
    }

    private fun verify(block: Fixture.() -> Unit) = runTest {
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

        fun open(handle: SavedStateHandle = SavedStateHandle(), store: ViewModelStore = ViewModelStore()): SelectColorViewModel {
            stores += store
            val factory = viewModelFactory { initializer { SelectColorViewModel(tokens, handle, ColorDialogNavigator()) } }
            return ViewModelProvider.create(store, factory)[SelectColorViewModel::class]
        }

        fun advance() = scope.runCurrent()
        fun clear() { stores.forEach { it.clear() } }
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
