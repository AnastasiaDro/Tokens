package com.cerebus.tokens.kmp.spike

import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.createGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import navigation.photoDestination
import navigation.tokensDestinations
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun theActualGraphKeepsOnlyBoardBackedDialogsActive() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val store = ViewModelStore()
        try {
            val nav = NavHostController()
            nav.setViewModelStore(store)
            nav.navigatorProvider.addNavigator(ComposeNavigator())
            nav.navigatorProvider.addNavigator(DialogNavigator())
            nav.graph = nav.createGraph(startDestination = Board) {
                tokensDestinations<Board, Settings, IosCountDestination, IosColorDestination>(
                    nav, Settings, ::IosCountDestination, IosColorDestination,
                    IosCountDialogProperties, IosColorDialogProperties,
                    openPhoto = { nav.navigate(IosPhotoDestination) },
                    settingsLinks = { {} },
                    board = { _, _ -> },
                    settings = { _, _ -> },
                    count = { _, _ -> },
                    color = { _, _ -> },
                )
                photoDestination<IosPhotoDestination>(nav, IosPhotoDialogProperties) { _, _ -> }
            }
            val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
                lifecycle.destinationChanged(controller)
            }
            nav.addOnDestinationChangedListener(listener)
            val board = requireNotNull(nav.currentBackStackEntry)
            lifecycle.bind(board.id, { events += "start" }, { events += "stop" }).use {
                lifecycle.sceneChanged(true)
                nav.navigate(IosCountDestination(COUNT))
                assertEquals(listOf("start"), events)
                nav.popBackStack()
                nav.navigate(IosPhotoDestination)
                assertEquals(listOf("start"), events)
                lifecycle.sceneChanged(false)
                lifecycle.sceneChanged(true)
                assertEquals(listOf("start", "stop", "start"), events)
                nav.popBackStack()
                nav.navigate(Settings)
                nav.navigate(IosCountDestination(COUNT))
                assertEquals(listOf("start", "stop", "start", "stop"), events)
                nav.popBackStack()
                nav.popBackStack()
                assertEquals(listOf("start", "stop", "start", "stop", "start"), events)
            }
            nav.removeOnDestinationChangedListener(listener)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    private fun bindBoard() = lifecycle.bind(BOARD, { events += "start" }, { events += "stop" })

    private companion object {
        const val BOARD = "board-entry"
        const val COUNT = 5
    }
}
