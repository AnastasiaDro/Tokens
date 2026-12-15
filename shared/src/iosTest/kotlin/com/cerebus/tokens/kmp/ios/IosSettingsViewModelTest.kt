package com.cerebus.tokens.kmp.ios

import presentation.tokens_screen.CountDialogDelegate
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.persistence.IosRepositories
import presentation.state.TokensObservationSource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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
import presentation.settings_screen.SettingsWriteDelegate
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.settings_screen.ColorDialogDelegate
import presentation.settings_screen.ColorAction
import presentation.settings_screen.SettingsAction
import presentation.settings_screen.RecordingSettingsNavigator
import presentation.settings_screen.RecordingSettingsNavigator.Destination
import presentation.settings_screen.SettingsViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class IosSettingsViewModelTest {
    private val store = ViewModelStore()

    // runBlocking occupies the native test thread while the real DataStore performs I/O.
    @BeforeTest fun setUp() = Dispatchers.setMain(Dispatchers.Default)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test fun effectChangesSurviveReopening() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-settings-test-" + NSUUID().UUIDString).toPath()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val application = koinApplication { }
        try {
            val scope = CoroutineScope(firstJob + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = TokensObservationSource(repositories.tokens, repositories.effects, repositories.reinforcement, scope)
            application.modules(iosSettingsModule(source, repositories))
            val factory = viewModelFactory { initializer { application.koin.get<SettingsViewModel> { parametersOf(AppNavigation(), TEST_ENTRY, SavedStateHandle()) } } }
            val viewModel = ViewModelProvider.create(store, factory)[SettingsViewModel::class]
            val loaded = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.editable } }
            assertTrue(loaded != null, "Settings did not load: ${viewModel.state.value}")

            viewModel.onAction(SettingsAction.AnimationChanged(false))
            val animationSaved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.effects?.animation == false && !it.saving }
            }
            assertTrue(animationSaved != null, "Animation change was not observed")
            viewModel.onAction(SettingsAction.SoundChanged(false))
            val soundSaved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.effects?.sound == false && !it.saving }
            }
            assertTrue(soundSaved != null, "Sound change was not observed")
            assertFalse(requireNotNull(soundSaved).writeFailure)
            viewModel.onAction(SettingsAction.ReinforcementChanged(true))
            val photoSaved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.reinforcement?.enabled == true && !it.saving }
            }
            assertTrue(photoSaved != null, "Photo setting change was not observed")
            store.clear()
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            val effects = reopened.effects.settings.first()
            assertFalse(effects.animation)
            assertFalse(effects.sound)
            assertTrue(reopened.reinforcement.settings.first().enabled)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            store.clear()
            application.close()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun countActionUsesCurrentBoardCountAndObservesSavedChange() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-settings-count-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        val application = koinApplication { }
        try {
            val scope = CoroutineScope(job + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = TokensObservationSource(repositories.tokens, repositories.effects, repositories.reinforcement, scope)
            application.modules(iosSettingsModule(source, repositories))
            val navigator = RecordingSettingsNavigator()
            val factory = viewModelFactory {
                initializer {
                    SettingsViewModel(source.settingsSource,
                        SettingsWriteDelegate(repositories.effects, repositories.reinforcement), navigator,
                        CountDialogDelegate(SavedStateHandle(), repositories.tokens::resize),
                        ColorDialogDelegate(repositories.tokens, SavedStateHandle()))
                }
            }
            val viewModel = ViewModelProvider.create(store, factory)[SettingsViewModel::class]
            val initial = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.editable } }
            assertTrue(initial != null, "Settings did not load")
            var destination: Destination? = null
            val binding = navigator.bind { destination = it }

            viewModel.onAction(SettingsAction.SelectCountClicked)
            assertEquals(initial.count, viewModel.countDialog.value?.count)
            viewModel.onAction(SettingsAction.CountDialog(presentation.tokens_screen.SelectTokensNumberAction.Cancel))

            repositories.tokens.resize(TEST_COUNT)
            val updated = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.count == TEST_COUNT }
            }
            assertTrue(updated != null, "Saved count was not observed")
            viewModel.onAction(SettingsAction.SelectCountClicked)
            assertEquals(TEST_COUNT, viewModel.countDialog.value?.count)
            viewModel.onAction(SettingsAction.CountDialog(presentation.tokens_screen.SelectTokensNumberAction.Cancel))

            repositories.tokens.setColor(TEST_COLOR)
            val recolored = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.color == TEST_COLOR }
            }
            assertTrue(recolored != null, "Saved color was not observed")
            viewModel.onAction(SettingsAction.SelectColorClicked)
            assertTrue(viewModel.colorDialog.value != null)
            viewModel.onAction(SettingsAction.ColorDialog(ColorAction.Cancel))
            viewModel.onAction(SettingsAction.YoutubeClicked)
            assertEquals(Destination.Youtube, destination)
            viewModel.onAction(SettingsAction.OtherAppsClicked)
            assertEquals(Destination.OtherApps, destination)
            binding.close()
        } finally {
            job.cancelAndJoin()
            store.clear()
            application.close()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
        const val TEST_ENTRY = "settings-test"
        const val TEST_COUNT = 12
        val TEST_COLOR = 0xFF673AB7.toInt()
    }
}
