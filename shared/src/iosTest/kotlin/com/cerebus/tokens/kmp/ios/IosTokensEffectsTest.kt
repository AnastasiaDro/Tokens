package com.cerebus.tokens.kmp.ios

import presentation.tokens_screen.CountDialogDelegate
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import domain.models.Token
import domain.models.TokenColorSettings
import domain.repository.EffectsSettings
import domain.repository.INITIAL_BOARD_REVISION
import domain.repository.ReinforcementSettings
import domain.repository.TokenBoard
import domain.repository.TokenBoardRepository
import domain.repository.TokenChange
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioFile
import presentation.tokens_screen.TokensAction
import presentation.tokens_screen.RecordingTokensNavigator
import presentation.tokens_screen.TokensObservation
import presentation.tokens_screen.TokensSnapshot
import presentation.tokens_screen.TokensSource
import presentation.tokens_screen.TokensViewModel
import presentation.tokens_screen.winFanfareUri
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IosTokensEffectsTest {
    @OptIn(ExperimentalForeignApi::class)
    @Test fun sharedFanfareOpensWithNativeDecoder() {
        val uri = winFanfareUri()
        val url = requireNotNull(NSURL.URLWithString(uri))
        val path = requireNotNull(url.path)
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath(path), "Missing audio at $path")
        val audio = AVAudioFile(forReading = url, error = null)
        assertTrue(audio.length > 0, "Empty audio at $path")
    }

    @Test fun keepScreenOnFollowsActiveBoardAndClearsOnDisposal() = runTest {
        withBoard(keepScreenOn = true) { model, lifecycle, _, _ ->
            var keepScreenOn = false
            backgroundScope.bindIosTokensEffects(ENTRY, model, lifecycle, {}, {}) { keepScreenOn = it }.use {
                runCurrent()
                assertTrue(keepScreenOn)
                lifecycle.destinationChanged(null)
                assertFalse(keepScreenOn)
                lifecycle.destinationChanged(ENTRY)
                runCurrent()
                assertTrue(keepScreenOn)
                lifecycle.sceneChanged(false)
                assertFalse(keepScreenOn)
                lifecycle.sceneChanged(true)
                runCurrent()
                assertTrue(keepScreenOn)
            }
            assertFalse(keepScreenOn)
        }
    }

    @Test fun backgroundStopsSoundImmediatelyAndNextVictoryCanPlayAfterReturn() = runTest {
        withBoard { model, lifecycle, _, _ ->
            val sound = Sound()
            backgroundScope.bindIosTokensEffects(ENTRY, model, lifecycle, sound::play, sound::stop).use {
                runCurrent()
                model.onAction(TokensAction.TokenClicked(TOKEN))
                runCurrent()
                assertEquals(ONE_PLAY, sound.plays)
                assertTrue(sound.playing)

                val stops = sound.stops
                lifecycle.sceneChanged(false)
                assertTrue(sound.stops > stops)
                assertFalse(sound.playing)
                lifecycle.sceneChanged(true)
                runCurrent()
                assertEquals(ONE_PLAY, sound.plays)
                assertFalse(sound.playing)

                model.onAction(TokensAction.ClearClicked)
                runCurrent()
                model.onAction(TokensAction.TokenClicked(TOKEN))
                runCurrent()
                assertEquals(TWO_PLAYS, sound.plays)
                assertTrue(sound.playing)
            }
            assertFalse(sound.playing)
        }
    }

    @Test fun oldDisposalDoesNotStopReplacementSound() = runTest {
        withBoard { model, lifecycle, _, _ ->
            val sound = Sound()
            backgroundScope.bindIosTokensEffects(ENTRY, model, lifecycle, sound::play, sound::stop).use { old ->
                runCurrent()
                model.onAction(TokensAction.TokenClicked(TOKEN))
                runCurrent()
                assertTrue(sound.playing)

                backgroundScope.bindIosTokensEffects(ENTRY, model, lifecycle, sound::play, sound::stop).use {
                    runCurrent()
                    assertEquals(ONE_PLAY, sound.plays)
                    assertFalse(sound.playing)
                    model.onAction(TokensAction.ClearClicked)
                    runCurrent()
                    model.onAction(TokensAction.TokenClicked(TOKEN))
                    runCurrent()
                    assertEquals(TWO_PLAYS, sound.plays)
                    assertTrue(sound.playing)
                    val stops = sound.stops
                    old.close()
                    assertEquals(stops, sound.stops)
                    assertTrue(sound.playing)
                }
                assertFalse(sound.playing)
            }
        }
    }

    @Test fun leavingForSettingsBeforeWriteCompletesCannotPlayOnReturn() = runTest {
        withBoard { model, lifecycle, repository, navigator ->
            val sound = Sound()
            val gate = CompletableDeferred<Unit>()
            repository.beforeToggle = { gate.await() }
            navigator.bind { lifecycle.destinationChanged(null) }.use {
                backgroundScope.bindIosTokensEffects(ENTRY, model, lifecycle, sound::play, sound::stop).use {
                    runCurrent()
                    model.onAction(TokensAction.TokenClicked(TOKEN))
                    runCurrent()
                    assertTrue(model.state.value.saving)
                    model.onAction(TokensAction.SettingsClicked)
                    lifecycle.destinationChanged(ENTRY)
                    gate.complete(Unit)
                    runCurrent()
                    assertTrue(model.state.value.board?.tokens?.single()?.checked == true)
                    assertEquals(NO_PLAYS, sound.plays)
                    assertFalse(sound.playing)
                }
            }
        }
    }

    private fun TestScope.withBoard(
        keepScreenOn: Boolean = false,
        test: (
            TokensViewModel, IosBoardLifecycle, BoardRepository, RecordingTokensNavigator,
        ) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = BoardRepository()
            val source = TokensSource(
                current = { repository.board.value.observed(keepScreenOn) },
                observations = repository.board.map { it.observed(keepScreenOn) },
                retry = {},
            )
            val navigator = RecordingTokensNavigator()
            val factory = viewModelFactory { initializer { TokensViewModel(repository, source, navigator, CountDialogDelegate(SavedStateHandle(), repository::resize)) } }
            val model = ViewModelProvider.create(store, factory)[TokensViewModel::class]
            val lifecycle = IosBoardLifecycle().apply {
                destinationChanged(ENTRY)
                sceneChanged(true)
            }
            test(model, lifecycle, repository, navigator)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    private class Sound {
        var plays = NO_PLAYS
        var stops = NO_PLAYS
        var playing = false
        fun play() { plays++; playing = true }
        fun stop() { stops++; playing = false }
    }

    private class BoardRepository : TokenBoardRepository {
        override val board = MutableStateFlow(TokenBoard(listOf(Token(false, COLOR, TOKEN)), COLOR, INITIAL_BOARD_REVISION))
        override val colorSettings = MutableStateFlow(TokenColorSettings(COLOR))
        var beforeToggle: suspend () -> Unit = {}

        override suspend fun toggle(id: String): TokenChange {
            beforeToggle()
            val old = board.value
            val checked = !old.completed
            val new = old.copy(tokens = old.tokens.map { it.copy(isChecked = checked) }, revision = old.revision + REVISION_STEP)
            board.value = new
            return TokenChange(new, changed = true, completedByUser = checked)
        }

        override suspend fun clear() {
            val old = board.value
            board.value = old.copy(tokens = old.tokens.map { it.copy(isChecked = false) }, revision = old.revision + REVISION_STEP)
        }

        override suspend fun setChecked(id: String, checked: Boolean): TokenChange = error("Unexpected setChecked")
        override suspend fun resize(count: Int) = error("Unexpected resize")
        override suspend fun setColor(color: Int) = error("Unexpected setColor")
    }

    private companion object {
        const val ENTRY = "board-entry"
        const val TOKEN = "token"
        const val COLOR = -1
        const val NO_PLAYS = 0
        const val ONE_PLAY = 1
        const val TWO_PLAYS = 2
        const val REVISION_STEP = 1L

        fun TokenBoard.observed(keepScreenOn: Boolean) =
            TokensObservation(TokensSnapshot(this, EffectsSettings(animation = false, sound = true, keepBoardScreenOn = keepScreenOn), ReinforcementSettings()), loading = false)
    }
}
