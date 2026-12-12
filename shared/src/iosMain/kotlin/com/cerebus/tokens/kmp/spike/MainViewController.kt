package com.cerebus.tokens.kmp.spike

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.window.ComposeUIViewController
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import di.colorDialogViewModel
import di.countDialogViewModel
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
@Serializable internal data class IosCountDestination(val count: Int)
@Serializable internal data object IosColorDestination

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var navigateFromBoard: ((TokensDestination) -> Unit)? = null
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
                is TokensDestination.SelectCount, TokensDestination.Settings -> navigateFromBoard?.invoke(destination)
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

    private fun navigateSettings(destination: SettingsNavigator.Destination, nav: NavController) {
        when (destination) {
            SettingsNavigator.Destination.Back -> nav.popBackStack()
            is SettingsNavigator.Destination.SelectCount -> nav.navigate(IosCountDestination(destination.count))
            SettingsNavigator.Destination.SelectColor -> nav.navigate(IosColorDestination)
            SettingsNavigator.Destination.Youtube,
            SettingsNavigator.Destination.OtherApps -> Unit
        }
    }

    fun createViewController() = ComposeUIViewController {
        TokensSharedApp {
            val nav = rememberNavController()
            DisposableEffect(nav) {
                val navigate: (TokensDestination) -> Unit = { destination ->
                    if (nav.currentDestination?.hasRoute<Board>() == true) {
                        when (destination) {
                            TokensDestination.Settings -> nav.navigate(Settings) { launchSingleTop = true }
                            is TokensDestination.SelectCount -> nav.navigate(IosCountDestination(destination.count))
                            TokensDestination.Photo -> Unit
                        }
                    }
                }
                navigateFromBoard = navigate
                val listener = NavController.OnDestinationChangedListener { controller, destination, _ ->
                    if (navigateFromBoard === navigate) {
                        lifecycle.destinationChanged(
                            isBoard = destination.hasRoute<Board>(),
                            isBoardUnderDialog = destination.hasRoute<IosCountDestination>() &&
                                controller.previousBackStackEntry?.destination?.hasRoute<Board>() == true,
                        )
                    }
                }
                nav.addOnDestinationChangedListener(listener)
                onDispose {
                    nav.removeOnDestinationChangedListener(listener)
                    if (navigateFromBoard === navigate) {
                        navigateFromBoard = null
                        lifecycle.detach()
                    }
                }
            }
            KoinIsolatedContext(settingsKoinApplication) {
                NavHost(nav, startDestination = Board) {
                    tokensDestinations<Board, Settings>(
                        board = { IosTokensScreen(controller, sound) },
                        settings = { entry ->
                            IosSettingsRoute(settingsViewModel(entry)) { destination ->
                                if (nav.currentBackStackEntry == entry) {
                                    navigateSettings(destination, nav)
                                }
                            }
                        },
                    )
                    dialog<IosCountDestination>(dialogProperties = IosCountDialogProperties) { entry ->
                        IosCountDialog(entry, countDialogViewModel(entry)) {
                            if (nav.currentBackStackEntry == entry) nav.popBackStack()
                        }
                    }
                    dialog<IosColorDestination>(dialogProperties = IosColorDialogProperties) { entry ->
                        IosColorDialog(colorDialogViewModel(entry)) {
                            if (nav.currentBackStackEntry == entry) nav.popBackStack()
                        }
                    }
                }
            }
            if (photoDialog.value) {
                IosPhotoRoute(photoViewModel, photoPicker) { photoDialog.value = false }
            }
        }
    }
}
