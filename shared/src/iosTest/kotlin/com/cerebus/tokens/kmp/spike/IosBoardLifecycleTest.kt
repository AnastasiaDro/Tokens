package com.cerebus.tokens.kmp.spike

import kotlin.test.Test
import kotlin.test.assertEquals

class IosBoardLifecycleTest {
    private val events = mutableListOf<String>()
    private val lifecycle = IosBoardLifecycle({ events += "start" }, { events += "stop" })

    @Test fun sceneStartsBeforeGraphAndSettingsStayInactiveUntilReturn() {
        lifecycle.sceneChanged(true)
        assertEquals(emptyList(), events)
        lifecycle.destinationChanged(true)
        lifecycle.destinationChanged(false) // SettingsClicked already stopped the controller.
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(true)
        assertEquals(listOf("start"), events)
        lifecycle.destinationChanged(true)
        lifecycle.destinationChanged(true)
        lifecycle.sceneChanged(true)
        assertEquals(listOf("start", "start"), events)
    }

    @Test fun graphStartsBeforeSceneAndBackgroundReturnWaitsForForeground() {
        lifecycle.destinationChanged(true)
        assertEquals(emptyList(), events)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(false)
        lifecycle.sceneChanged(false)
        lifecycle.destinationChanged(true)
        assertEquals(listOf("start"), events)
        lifecycle.sceneChanged(true)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(false)
        lifecycle.detach()
        lifecycle.sceneChanged(true)
        assertEquals(listOf("start", "start", "stop"), events)
    }

    @Test fun detachedBoardStopsOnceAndReattachesInActiveScene() {
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(true)
        lifecycle.detach()
        lifecycle.detach()
        lifecycle.destinationChanged(true)
        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test fun boardUnderCountDialogRemainsActiveAndStillObservesSceneChanges() {
        lifecycle.destinationChanged(isBoard = true)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(isBoard = false, isBoardUnderDialog = true)
        assertEquals(listOf("start"), events)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(isBoard = true)
        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test fun countDialogOverSettingsKeepsBoardInactive() {
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(isBoard = true)
        lifecycle.destinationChanged(isBoard = false)
        lifecycle.destinationChanged(isBoard = false, isBoardUnderDialog = false)
        lifecycle.sceneChanged(false)
        lifecycle.sceneChanged(true)
        lifecycle.destinationChanged(isBoard = false)
        assertEquals(listOf("start"), events)
        lifecycle.destinationChanged(isBoard = true)
        assertEquals(listOf("start", "start"), events)
    }
}
