package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.mutableStateOf
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import di.settingsModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.koinApplication
import presentation.settings_screen.SettingsNavigator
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
    val colorDialog = mutableStateOf(false)
    val photoDialog = mutableStateOf(false)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    private val settingsKoinApplication = koinApplication { modules(settingsModule()) }
    private val settingsViewModel = IosSettingsViewModel(source, repositories.effects,
        repositories.reinforcement, settingsKoinApplication.koin.get<SettingsNavigator>(), scope)
    private val sound = IosWinSoundPlayer()
    private val photoPicker = IosPhotoPicker()
    private val photoViewModel = IosPhotoViewModel(source, repositories.reinforcement,
        IosPhotoNavigator(), scope, photoPicker.cameraAvailable)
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
                TokensDestination.Photo -> photoDialog.value = true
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
        sound.stop()
    }

    private fun showBoard() {
        screen.value = IosScreen.BOARD
        if (foreground) controller.onStart()
    }

    private fun navigateSettings(destination: SettingsNavigator.Destination) {
        when (destination) {
            SettingsNavigator.Destination.Back -> showBoard()
            is SettingsNavigator.Destination.SelectCount -> countDialog.value = destination.count
            SettingsNavigator.Destination.SelectColor -> colorDialog.value = true
            SettingsNavigator.Destination.Youtube,
            SettingsNavigator.Destination.OtherApps -> Unit
        }
    }

    fun createViewController() = ComposeUIViewController {
        TokensSharedApp {
            when (screen.value) {
                IosScreen.BOARD -> IosTokensScreen(controller, sound)
                IosScreen.SETTINGS -> IosSettingsRoute(settingsViewModel, ::navigateSettings)
            }
            countDialog.value?.let { initialCount ->
                IosCountDialog(initialCount, repositories.tokens, scope) { countDialog.value = null }
            }
            if (colorDialog.value) {
                IosColorDialog(repositories.tokens) { colorDialog.value = false }
            }
            if (photoDialog.value) {
                IosPhotoRoute(photoViewModel, photoPicker) { photoDialog.value = false }
            }
        }
    }
}
