package com.cerebus.tokens.kmp.spike

import kotlin.test.Test
import kotlin.test.assertEquals

class IosBoardLifecycleTest {
    private val events = mutableListOf<String>()
    private val lifecycle = IosBoardLifecycle()

    @Test fun sceneStartsBeforeGraphAndSettingsStayInactiveUntilReturn() {
        lifecycle.sceneChanged(true)
        bindBoard()
        assertEquals(emptyList(), events)
        lifecycle.destinationChanged(BOARD)
        lifecycle.destinationChanged(null)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(true)
        assertEquals(listOf("start", "stop"), events)
        lifecycle.destinationChanged(BOARD)
        lifecycle.destinationChanged(BOARD)
        lifecycle.sceneChanged(true)
        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test fun graphStartsBeforeSceneAndBackgroundReturnWaitsForForeground() {
        lifecycle.destinationChanged(BOARD)
        bindBoard()
        assertEquals(emptyList(), events)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(null)
        lifecycle.sceneChanged(false)
        lifecycle.destinationChanged(BOARD)
        assertEquals(listOf("start", "stop"), events)
        lifecycle.sceneChanged(true)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(false)
        assertEquals(listOf("start", "stop", "start", "stop"), events)
    }

    @Test fun boardUnderCountDialogRemainsActiveAndStillObservesSceneChanges() {
        lifecycle.destinationChanged(BOARD)
        lifecycle.sceneChanged(true)
        bindBoard()
        lifecycle.destinationChanged(BOARD)
        assertEquals(listOf("start"), events)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(BOARD)
        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test fun oldDisposalCannotStopReplacementBinding() {
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(BOARD)
        val old = bindBoard()
        val replacement = lifecycle.bind(BOARD, { events += "new start" }, { events += "new stop" })
        old.close()
        assertEquals(listOf("start", "stop", "new start"), events)
        replacement.close()
        assertEquals(listOf("start", "stop", "new start", "new stop"), events)
    }

    private fun bindBoard() = lifecycle.bind(BOARD, { events += "start" }, { events += "stop" })

    private companion object {
        const val BOARD = "board-entry"
    }
}
