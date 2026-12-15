package com.cerebus.tokens.kmp.ios

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.persistence.IosRepositories
import presentation.state.TokensObservationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.dsl.koinApplication
import org.koin.core.parameter.parametersOf
import navigation.AppNavigation
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.settings_screen.SettingsAction
import presentation.settings_screen.SettingsSource
import presentation.settings_screen.SettingsViewModel
import presentation.tokens_screen.TokensAction
import presentation.tokens_screen.TokensSource
import presentation.tokens_screen.TokensViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IosTokensSourceTest {
    @Test fun clickThroughViewModelSurvivesReopening() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-view-model-test-" + NSUUID().UUIDString).toPath()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val store = ViewModelStore()
        val application = koinApplication {}
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val scope = CoroutineScope(firstJob + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = TokensObservationSource(repositories.tokens, repositories.effects, repositories.reinforcement, scope)
            application.modules(iosSettingsModule(source, repositories))
            assertSame(source.tokensSource, application.koin.get<TokensSource>())
            assertSame(source.settingsSource, application.koin.get<SettingsSource>())
            val factory = viewModelFactory {
                initializer { application.koin.get<TokensViewModel> { parametersOf(AppNavigation(), BOARD_ENTRY, SavedStateHandle()) } }
                initializer { application.koin.get<SettingsViewModel> { parametersOf(AppNavigation(), SETTINGS_ENTRY, SavedStateHandle()) } }
            }
            val viewModel = ViewModelProvider.create(store, factory)[TokensViewModel::class]
            val observed = withTimeoutOrNull(TEST_TIMEOUT_MS) { source.state.first { it.ready } }
            assertTrue(observed?.ready == true, "Source state: ${source.state.value}")
            val loaded = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { !it.loading && it.board != null } }
            assertTrue(loaded != null, "ViewModel state: ${viewModel.state.value}")
            val id = requireNotNull(loaded.board).tokens.first().id
            viewModel.onStart()
            viewModel.onAction(TokensAction.TokenClicked(id))
            val saved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.board?.tokens?.first()?.checked == true && !it.saving }
            }
            assertTrue(saved != null, "ViewModel did not publish the saved click")
            assertFalse(requireNotNull(saved).writeFailure)
            val settings = ViewModelProvider.create(store, factory)[SettingsViewModel::class]
            settings.onAction(SettingsAction.ReinforcementChanged(true))
            val photoEnabled = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.reinforcement?.enabled == true }
            }
            assertTrue(photoEnabled != null, "Source did not observe the photo setting")
            store.clear()
            source.close()
            repositories.effects.setSound(false)
            assertFalse(repositories.effects.settings.first().sound)
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            assertEquals(saved.board?.revision, reopened.tokens.board.first().revision)
            assertTrue(reopened.tokens.board.first().tokens.first().isChecked)
            assertEquals(id, reopened.tokens.board.first().tokens.first().id)
            assertTrue(reopened.reinforcement.settings.first().enabled)
            assertFalse(reopened.effects.settings.first().sound)
        } finally {
            store.clear()
            application.close()
            Dispatchers.resetMain()
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private companion object {
        const val SETTINGS_ENTRY = "settings-test"
        const val BOARD_ENTRY = "board-test"
        const val TEST_TIMEOUT_MS = 5_000L
    }
}
