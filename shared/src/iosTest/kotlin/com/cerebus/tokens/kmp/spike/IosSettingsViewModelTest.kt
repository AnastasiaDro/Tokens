package com.cerebus.tokens.kmp.spike

import presentation.settings_screen.SettingsAction
import data.persistence.IosRepositories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosSettingsViewModelTest {
    @Test fun effectChangesSurviveReopening() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-settings-test-" + NSUUID().UUIDString).toPath()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val scope = CoroutineScope(firstJob + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = IosTokensSource(repositories, scope)
            val viewModel = IosSettingsViewModel(source, repositories.effects, repositories.reinforcement,
                IosSettingsNavigator(), scope)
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
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            val effects = reopened.effects.settings.first()
            assertFalse(effects.animation)
            assertFalse(effects.sound)
            assertTrue(reopened.reinforcement.settings.first().enabled)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun disposingOldNavigatorBindingKeepsCurrentOne() {
        val navigator = IosSettingsNavigator()
        var destination: IosSettingsNavigator.Destination? = null
        val old = navigator.bind { destination = it }
        val current = navigator.bind { destination = it }
        old.close()
        navigator.selectCount(TEST_COUNT)
        assertEquals(IosSettingsNavigator.Destination.SelectCount(TEST_COUNT), destination)
        current.close()
        navigator.back()
        assertEquals(IosSettingsNavigator.Destination.SelectCount(TEST_COUNT), destination)
    }

    @Test fun countActionUsesCurrentBoardCountAndObservesSavedChange() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-settings-count-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        try {
            val scope = CoroutineScope(job + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = IosTokensSource(repositories, scope)
            val navigator = IosSettingsNavigator()
            val viewModel = IosSettingsViewModel(source, repositories.effects, repositories.reinforcement,
                navigator, scope)
            val initial = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.editable } }
            assertTrue(initial != null, "Settings did not load")
            var destination: IosSettingsNavigator.Destination? = null
            val binding = navigator.bind { destination = it }

            viewModel.onAction(SettingsAction.SelectCountClicked)
            assertEquals(IosSettingsNavigator.Destination.SelectCount(initial.count!!), destination)

            repositories.tokens.resize(TEST_COUNT)
            val updated = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.count == TEST_COUNT }
            }
            assertTrue(updated != null, "Saved count was not observed")
            viewModel.onAction(SettingsAction.SelectCountClicked)
            assertEquals(IosSettingsNavigator.Destination.SelectCount(TEST_COUNT), destination)

            repositories.tokens.setColor(TEST_COLOR)
            val recolored = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.color == TEST_COLOR }
            }
            assertTrue(recolored != null, "Saved color was not observed")
            viewModel.onAction(SettingsAction.SelectColorClicked)
            assertEquals(IosSettingsNavigator.Destination.SelectColor, destination)
            viewModel.onAction(SettingsAction.YoutubeClicked)
            assertEquals(IosSettingsNavigator.Destination.Youtube, destination)
            viewModel.onAction(SettingsAction.OtherAppsClicked)
            assertEquals(IosSettingsNavigator.Destination.OtherApps, destination)
            binding.close()
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
        const val TEST_COUNT = 12
        val TEST_COLOR = 0xFF673AB7.toInt()
    }
}
