package com.cerebus.tokens.kmp.spike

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
            val viewModel = IosSettingsViewModel(source, repositories.effects, IosSettingsNavigator(), scope)
            val loaded = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.editable } }
            assertTrue(loaded != null, "Settings did not load: ${viewModel.state.value}")

            viewModel.onAction(IosSettingsAction.AnimationChanged(false))
            val animationSaved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.effects?.animation == false && !it.saving }
            }
            assertTrue(animationSaved != null, "Animation change was not observed")
            viewModel.onAction(IosSettingsAction.SoundChanged(false))
            val soundSaved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.effects?.sound == false && !it.saving }
            }
            assertTrue(soundSaved != null, "Sound change was not observed")
            assertFalse(requireNotNull(soundSaved).writeFailure)
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            val effects = reopened.effects.settings.first()
            assertFalse(effects.animation)
            assertFalse(effects.sound)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun disposingOldNavigatorBindingKeepsCurrentOne() {
        val navigator = IosSettingsNavigator()
        var destination = ""
        val old = navigator.bind { destination = "old" }
        val current = navigator.bind { destination = "current" }
        old.close()
        navigator.back()
        assertEquals("current", destination)
        current.close()
        navigator.back()
        assertEquals("current", destination)
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
    }
}
