package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.window.ComposeUIViewController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import presentation.tokens_screen.TokensController

fun mainViewController() = IosApp.createViewController()

fun iosAppOnStart() = IosApp.controller.onStart()

fun iosAppOnStop() = IosApp.controller.onStop()

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    val controller = TokensController(
        repositories.tokens,
        source.state,
        source.state.value,
        { source.state.value },
        source::retry,
        {},
        scope,
    )

    fun createViewController() = ComposeUIViewController { TokensSharedApp() }
}
