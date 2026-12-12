package com.cerebus.tokens.kmp.spike

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.window.ComposeUIViewController
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import di.settingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable
import navigation.tokensDestinations
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import presentation.settings_screen.SettingsNavigator
import presentation.tokens_screen.TokensController
import presentation.tokens_screen.TokensDestination

fun mainViewController() = IosApp.createViewController()

fun iosAppOnStart() = IosApp.onStart()

fun iosAppOnStop() = IosApp.onStop()

@Serializable private data object Board
@Serializable private data object Settings

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var openSettings: (() -> Unit)? = null
    val countDialog = mutableStateOf<Int?>(null)
    val colorDialog = mutableStateOf(false)
    val photoDialog = mutableStateOf(false)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    private val settingsKoinApplication = koinApplication {
        modules(iosSettingsModule(source, repositories))
    }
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
                TokensDestination.Settings -> openSettings?.invoke()
                TokensDestination.Photo -> photoDialog.value = true
            }
        },
        scope,
    )

    private val lifecycle = IosBoardLifecycle(controller::onStart, controller::onStop)

    fun onStart() = lifecycle.sceneChanged(true)

    fun onStop() {
        lifecycle.sceneChanged(false)
        sound.stop()
    }

    private fun navigateSettings(destination: SettingsNavigator.Destination, back: () -> Unit) {
        when (destination) {
            SettingsNavigator.Destination.Back -> back()
            is SettingsNavigator.Destination.SelectCount -> countDialog.value = destination.count
            SettingsNavigator.Destination.SelectColor -> colorDialog.value = true
            SettingsNavigator.Destination.Youtube,
            SettingsNavigator.Destination.OtherApps -> Unit
        }
    }

    fun createViewController() = ComposeUIViewController {
        TokensSharedApp {
            val nav = rememberNavController()
            DisposableEffect(nav) {
                val open: () -> Unit = {
                    if (nav.currentDestination?.hasRoute<Board>() == true) {
                        nav.navigate(Settings) { launchSingleTop = true }
                    }
                }
                openSettings = open
                val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                    if (openSettings === open) lifecycle.destinationChanged(destination.hasRoute<Board>())
                }
                nav.addOnDestinationChangedListener(listener)
                onDispose {
                    nav.removeOnDestinationChangedListener(listener)
                    if (openSettings === open) {
                        openSettings = null
                        lifecycle.detach()
                    }
                }
            }
            NavHost(nav, startDestination = Board) {
                tokensDestinations<Board, Settings>(
                    board = { IosTokensScreen(controller, sound) },
                    settings = { entry ->
                        KoinIsolatedContext(settingsKoinApplication) {
                            IosSettingsRoute(settingsViewModel(entry)) { destination ->
                                if (nav.currentBackStackEntry == entry) {
                                    navigateSettings(destination) { nav.popBackStack() }
                                }
                            }
                        }
                    },
                )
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
