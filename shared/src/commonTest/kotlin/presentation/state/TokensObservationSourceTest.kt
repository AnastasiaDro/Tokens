package presentation.state

import domain.models.Token
import domain.models.TokenColorSettings
import domain.repository.EffectsSettings
import domain.repository.INITIAL_BOARD_REVISION
import domain.repository.ReinforcementRepository
import domain.repository.ReinforcementSettings
import domain.repository.TokenBoard
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import presentation.settings_screen.SettingsSnapshot
import presentation.settings_screen.TokenSettingsState
import presentation.tokens_screen.TokensObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TokensObservationSourceTest {
    private val board = CountedFlow(INITIAL_BOARD)
    private val effects = CountedFlow(EffectsSettings())
    private val photo = CountedFlow(ReinforcementSettings())
    private val reads = listOf(board, effects, photo)

    @Test fun waitsForAllInputsAndKeepsCurrentAndUpdatesWithoutUiSubscribers() = runTest {
        val gate = CompletableDeferred<Unit>()
        effects.gate = gate
        val source = create(backgroundScope)
        runCurrent()
        assertEquals(TokensObservation(), source.tokensSource.current())
        assertTrue(source.settingsSource.current().loading)
        assertEquals(null, source.settingsSource.current().snapshot)
        gate.complete(Unit)
        runCurrent()
        assertTrue(source.state.value.ready)

        val boardUi = backgroundScope.launch { source.tokensSource.observations.collect() }
        val settingsUi = backgroundScope.launch { source.settingsSource.observations.collect() }
        runCurrent()
        boardUi.cancel()
        settingsUi.cancel()
        val updatedBoard = INITIAL_BOARD.copy(color = NEW_COLOR, revision = NEW_REVISION)
        val updatedEffects = EffectsSettings(animation = false, sound = false)
        val updatedPhoto = ReinforcementSettings(enabled = true, photoUri = PHOTO_URI)
        board.value.value = updatedBoard
        effects.value.value = updatedEffects
        photo.value.value = updatedPhoto
        runCurrent()

        val current = source.tokensSource.current()
        assertSame(updatedBoard, current.snapshot?.board)
        assertEquals(current, source.tokensSource.observations.first())
        val settings = source.settingsSource.current()
        assertEquals(SettingsSnapshot(TokenSettingsState(updatedBoard.count, NEW_COLOR), updatedEffects, updatedPhoto), settings.snapshot)
        assertEquals(settings, source.settingsSource.observations.first())
        source.tokensSource.retry()
        source.settingsSource.retry()
        runCurrent()
        reads.forEach { assertEquals(SINGLE_SUBSCRIPTION, it.starts) }
    }

    @Test fun retriesFromBothAdaptersShareOneAttemptAndKeepLastSnapshotUntilSuccess() = runTest {
        val source = create(backgroundScope)
        runCurrent()
        val saved = source.state.value.snapshot
        effects.fail.value = true
        runCurrent()
        assertEquals(TokensObservation(saved, loading = false, readFailure = true), source.state.value)
        reads.forEach { assertEquals(NO_SUBSCRIPTIONS, it.active) }

        val gate = CompletableDeferred<Unit>()
        effects.gate = gate
        effects.fail.value = false
        launch { source.settingsSource.retry() }
        launch { source.tokensSource.retry() }
        runCurrent()
        assertEquals(TokensObservation(saved, loading = true, readFailure = true), source.state.value)
        assertTrue(source.settingsSource.current().readFailure)
        source.settingsSource.retry()
        runCurrent()
        reads.forEach {
            assertEquals(ATTEMPTS_AFTER_RETRY, it.starts)
            assertEquals(SINGLE_SUBSCRIPTION, it.maximumActive)
        }
        gate.complete(Unit)
        runCurrent()
        assertTrue(source.state.value.ready)
        assertFalse(source.settingsSource.current().readFailure)
    }

    @Test fun initialFailureKeepsSnapshotEmptyDuringRepeatedFailuresAndRecovers() = runTest {
        effects.fail.value = true
        val source = create(backgroundScope)
        runCurrent()
        val failed = TokensObservation(loading = false, readFailure = true)
        assertEquals(failed, source.state.value)
        repeat(ATTEMPTS_AFTER_RETRY) {
            source.tokensSource.retry()
            assertEquals(failed.copy(loading = true), source.state.value)
            runCurrent()
            assertEquals(failed, source.state.value)
        }
        effects.fail.value = false
        source.settingsSource.retry()
        runCurrent()
        assertTrue(source.state.value.ready)
    }

    @Test fun closingCancelsActiveReadsWithoutCancellingSiblings() = runTest {
        val sibling = backgroundScope.launch { CompletableDeferred<Unit>().await() }
        val source = create(backgroundScope)
        runCurrent()
        source.close()
        runCurrent()
        assertTrue(sibling.isActive)
        assertTrue(source.state.value.ready)
        reads.forEach { assertEquals(NO_SUBSCRIPTIONS, it.active) }
    }

    @Test fun closingFailedSourceRejectsRetry() = runTest {
        val source = create(backgroundScope)
        runCurrent()
        effects.fail.value = true
        runCurrent()
        val failed = source.state.value
        source.close()
        source.settingsSource.retry()
        runCurrent()
        assertEquals(failed, source.state.value)
        reads.forEach {
            assertEquals(NO_SUBSCRIPTIONS, it.active)
            assertEquals(SINGLE_SUBSCRIPTION, it.starts)
        }
    }

    @Test fun parentCancellationStopsAllReadsWithoutPublishingError() = runTest {
        val source = create(backgroundScope)
        runCurrent()
        backgroundScope.cancel()
        runCurrent()
        assertTrue(source.state.value.ready)
        reads.forEach { assertEquals(NO_SUBSCRIPTIONS, it.active) }
    }

    private fun create(scope: CoroutineScope) = TokensObservationSource(
        object : TokenBoardRepository {
            override val board = this@TokensObservationSourceTest.board.flow
            override val colorSettings = flow<TokenColorSettings> { error("Unexpected color history read") }
            override suspend fun toggle(id: String): Nothing = error("Unexpected write")
            override suspend fun setChecked(id: String, checked: Boolean): Nothing = error("Unexpected write")
            override suspend fun resize(count: Int): Nothing = error("Unexpected write")
            override suspend fun setColor(color: Int): Nothing = error("Unexpected write")
            override suspend fun clear(): Nothing = error("Unexpected write")
        },
        object : WinEffectsRepository {
            override val settings = effects.flow
            override suspend fun setAnimation(enabled: Boolean): Nothing = error("Unexpected write")
            override suspend fun setKeepBoardScreenOn(enabled: Boolean): Nothing = error("Unexpected write")
            override suspend fun setSound(enabled: Boolean): Nothing = error("Unexpected write")
        },
        object : ReinforcementRepository {
            override val settings = photo.flow
            override suspend fun setEnabled(enabled: Boolean): Nothing = error("Unexpected write")
            override suspend fun setPhotoUri(uri: String): Nothing = error("Unexpected write")
        },
        scope,
    )

    private class CountedFlow<T>(initial: T) {
        val value = MutableStateFlow(initial)
        val fail = MutableStateFlow(false)
        var gate: CompletableDeferred<Unit>? = null
        var starts = NO_SUBSCRIPTIONS
        var active = NO_SUBSCRIPTIONS
        var maximumActive = NO_SUBSCRIPTIONS
        val flow = flow {
            starts++
            active++
            maximumActive = maxOf(maximumActive, active)
            try {
                gate?.await()
                emitAll(combine(value, fail) { value, failed ->
                    check(!failed) { "Read failed" }
                    value
                })
            } finally {
                active--
            }
        }
    }

    private companion object {
        const val NO_SUBSCRIPTIONS = 0
        const val SINGLE_SUBSCRIPTION = 1
        const val ATTEMPTS_AFTER_RETRY = 2
        const val INITIAL_COLOR = 10
        const val NEW_COLOR = 20
        const val NEW_REVISION = 8L
        const val PHOTO_URI = "file:///test/photo.jpg"
        val INITIAL_BOARD = TokenBoard(listOf(Token(true, INITIAL_COLOR, "marked")), INITIAL_COLOR, INITIAL_BOARD_REVISION)
    }
}
