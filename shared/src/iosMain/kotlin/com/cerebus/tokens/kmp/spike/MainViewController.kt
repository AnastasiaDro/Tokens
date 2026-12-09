package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.mutableStateOf
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import presentation.tokens_screen.TokensController
import presentation.tokens_screen.TokensDestination

fun mainViewController() = IosApp.createViewController()

fun iosAppOnStart() = IosApp.onStart()

fun iosAppOnStop() = IosApp.onStop()

internal enum class IosScreen { BOARD, SETTINGS }

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var foreground = false
    val screen = mutableStateOf(IosScreen.BOARD)
    val countDialog = mutableStateOf<Int?>(null)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    private val settingsNavigator = IosSettingsNavigator()
    private val settingsViewModel = IosSettingsViewModel(source, repositories.effects, settingsNavigator, scope)
    val controller = TokensController(
        repositories.tokens,
        source.state,
        source.state.value,
        { source.state.value },
        source::retry,
        { destination ->
            when (destination) {
                is TokensDestination.SelectCount -> countDialog.value = destination.count
                TokensDestination.Settings -> screen.value = IosScreen.SETTINGS
                TokensDestination.Photo -> Unit
            }
        },
        scope,
    )

    fun onStart() {
        foreground = true
        if (screen.value == IosScreen.BOARD) controller.onStart()
    }

    fun onStop() {
        foreground = false
        controller.onStop()
    }

    private fun showBoard() {
        screen.value = IosScreen.BOARD
        if (foreground) controller.onStart()
    }

    fun createViewController() = ComposeUIViewController {
        TokensSharedApp {
            when (screen.value) {
                IosScreen.BOARD -> IosTokensScreen(controller, repositories.tokens, scope, countDialog)
                IosScreen.SETTINGS -> IosSettingsRoute(settingsViewModel, ::showBoard)
            }
        }
    }
}
