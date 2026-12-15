package com.cerebus.tokens.kmp.ios

import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import data.persistence.IosRepositories
import di.countDialogModule
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import navigation.popEntryIfCurrent
import navigation.guardedDialog
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.core.annotation.KoinInternalApi
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.viewmodel.resolveViewModel
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.SelectTokensNumberAlertData
import presentation.state.SaveState
import presentation.tokens_screen.SelectTokensNumberAction.Cancel
import presentation.tokens_screen.SelectTokensNumberAction.Confirm
import presentation.tokens_screen.SelectTokensNumberAction.Select
import presentation.tokens_screen.SelectTokensNumberViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class, KoinInternalApi::class)
class IosCountDialogTest {
    @Test
    fun usesSeparateNavigationEntriesAndWritesOnceWithExistingProgress() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-count-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        val repositories = IosRepositories(directory, CoroutineScope(job + Dispatchers.Default))
        val tokens = repositories.tokens
        val attempts = MutableStateFlow(emptyList<Int>())
        val application = koinApplication {
            modules(countDialogModule(), module {
                single<TokenBoardRepository> {
                    object : TokenBoardRepository by tokens {
                        override suspend fun resize(count: Int) {
                            attempts.update { it + count }
                            tokens.resize(count)
                        }
                    }
                }
            })
        }
        val store = ViewModelStore()
        // Navigation checks the Main dispatcher while runBlocking occupies the native test thread.
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val nav = NavHostController()
            nav.setViewModelStore(store)
            nav.navigatorProvider.addNavigator(ComposeNavigator())
            nav.navigatorProvider.addNavigator(DialogNavigator())
            nav.graph = nav.createGraph(startDestination = TestBoard) {
                composable<TestBoard> {}
                guardedDialog<IosCountDestination>(nav, IosCountDialogProperties) { _, _ -> }
                guardedDialog<IosColorDestination>(nav, IosColorDialogProperties) { _, _ -> }
            }
            val boardEntry = nav.currentBackStackEntry
            fun resolve(entry: NavBackStackEntry): SelectTokensNumberViewModel = resolveViewModel(
                vmClass = SelectTokensNumberViewModel::class,
                viewModelStore = entry.viewModelStore,
                extras = entry.defaultViewModelCreationExtras,
                scope = application.koin.scopeRegistry.rootScope,
            )
            fun open(count: Int): Pair<NavBackStackEntry, SelectTokensNumberViewModel> {
                nav.navigate(IosCountDestination(count))
                val entry = requireNotNull(nav.currentBackStackEntry)
                val viewModel = resolve(entry)
                viewModel.initialize(SelectTokensNumberAlertData(
                    MIN_TOKEN_COUNT, MAX_TOKEN_COUNT, entry.toRoute<IosCountDestination>().count,
                ))
                return entry to viewModel
            }

            val marked = tokens.board.first().tokens.first().id
            tokens.setChecked(marked, true)
            val original = tokens.board.first()
            val (cancelledEntry, cancelled) = open(original.count)
            assertSame(cancelled, resolve(cancelledEntry))
            cancelled.navigator.bind { nav.popEntryIfCurrent(cancelledEntry) }.use {
                cancelled.onAction(Select(NEW_COUNT))
                cancelled.onAction(Cancel)
            }
            assertSame(boardEntry, nav.currentBackStackEntry)
            assertEquals(original, tokens.board.first())
            assertTrue(attempts.value.isEmpty())

            val (_, confirmed) = open(original.count)
            assertNotSame(cancelled, confirmed)
            assertEquals(original.count, confirmed.state.value.count)
            confirmed.onAction(Select(NEW_COUNT))
            confirmed.onAction(Confirm)
            confirmed.onAction(Confirm)
            withTimeout(TEST_TIMEOUT_MS) { confirmed.state.first { it.save == SaveState.SAVED } }
            val updated = tokens.board.first()
            assertEquals(NEW_COUNT, updated.count)
            assertTrue(updated.tokens.first { it.id == marked }.isChecked)
            assertEquals(listOf(NEW_COUNT), attempts.value)
            assertTrue(nav.popBackStack())
            assertSame(boardEntry, nav.currentBackStackEntry)

            val (_, reopened) = open(updated.count)
            assertNotSame(confirmed, reopened)
            assertEquals(NEW_COUNT, reopened.state.value.count)
            assertEquals(SaveState.IDLE, reopened.state.value.save)
            assertEquals(listOf(NEW_COUNT), attempts.value)
        } finally {
            store.clear()
            application.close()
            job.cancelAndJoin()
            Dispatchers.resetMain()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Serializable private data object TestBoard

    private companion object {
        const val NEW_COUNT = 12
        const val TEST_TIMEOUT_MS = 5_000L
    }
}
