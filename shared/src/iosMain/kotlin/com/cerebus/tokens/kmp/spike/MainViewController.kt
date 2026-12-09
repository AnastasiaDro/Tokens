package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.mutableStateOf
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
    val countDialog = mutableStateOf<Int?>(null)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    val controller = TokensController(
        repositories.tokens,
        source.state,
        source.state.value,
        { source.state.value },
        source::retry,
        { destination ->
            if (destination is presentation.tokens_screen.TokensDestination.SelectCount) {
                countDialog.value = destination.count
            }
        },
        scope,
    )

    fun createViewController() = ComposeUIViewController {
        TokensSharedApp { IosTokensScreen(controller, repositories.tokens, scope, countDialog) }
    }
}
