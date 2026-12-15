package com.cerebus.tokens.kmp.ios

import androidx.compose.ui.window.ComposeUIViewController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.koinApplication
import presentation.state.TokensObservationSource

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = TokensObservationSource(
        repositories.tokens, repositories.effects, repositories.reinforcement, scope,
    )
    private val settingsKoinApplication = koinApplication {
        modules(iosSettingsModule(source, repositories), iosPhotoModule(repositories))
    }
    private val lifecycle = IosBoardLifecycle()

    fun onStart() = lifecycle.sceneChanged(true)

    fun onStop() = lifecycle.sceneChanged(false)

    fun createViewController() = ComposeUIViewController {
        IosNavHost(settingsKoinApplication, lifecycle)
    }
}
