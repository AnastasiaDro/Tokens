package com.cerebus.tokens.kmp.spike

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.window.ComposeUIViewController
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import di.colorDialogViewModel
import di.countDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable
import navigation.tokensDestinations
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import presentation.settings_screen.SettingsNavigator
import presentation.photo.PhotoNavigator
import presentation.photo.PhotoViewModel
import presentation.tokens_screen.TokensNavigator
import presentation.tokens_screen.TokensRoute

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
    private var boardNav: NavHostController? = null
    val photoDialog = mutableStateOf(false)
    val repositories = IosRepositories(iosStorageDirectory(), scope)
    private val source = IosTokensSource(repositories, scope)
    private val settingsKoinApplication = koinApplication {
        modules(iosSettingsModule(source, repositories))
    }
    private val photoPicker = IosPhotoPicker()
    private val lifecycle = IosBoardLifecycle()

    fun onStart() = lifecycle.sceneChanged(true)

    fun onStop() = lifecycle.sceneChanged(false)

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
                boardNav = nav
                val listener = NavController.OnDestinationChangedListener { controller, destination, _ ->
                    if (boardNav === nav) {
                        val boardEntry = when {
                            destination.hasRoute<Board>() -> controller.currentBackStackEntry
                            destination.hasRoute<IosCountDestination>() ->
                                controller.previousBackStackEntry?.takeIf { it.destination.hasRoute<Board>() }
                            else -> null
                        }
                        lifecycle.destinationChanged(boardEntry?.id)
                    }
                }
                nav.addOnDestinationChangedListener(listener)
                onDispose {
                    nav.removeOnDestinationChangedListener(listener)
                    if (boardNav === nav) {
                        boardNav = null
                        lifecycle.destinationChanged(null)
                    }
                }
            }
            KoinIsolatedContext(settingsKoinApplication) {
                NavHost(nav, startDestination = Board) {
                    tokensDestinations<Board, Settings>(
                        board = { entry ->
                            val viewModel = tokensViewModel(entry)
                            IosTokensEffects(entry.id, viewModel, lifecycle)
                            TokensRoute(viewModel, onNavigate = { destination ->
                                if (nav.currentBackStackEntry == entry) {
                                    when (destination) {
                                        TokensNavigator.Destination.Settings -> nav.navigate(Settings) { launchSingleTop = true }
                                        is TokensNavigator.Destination.SelectCount -> nav.navigate(IosCountDestination(destination.count))
                                        TokensNavigator.Destination.Photo -> photoDialog.value = true
                                    }
                                }
                            }, content = { state, onAction -> IosTokensScreen(state, onAction) })
                        },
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
                val store = remember { ViewModelStore() }
                val viewModel = remember(store) {
                    val factory = viewModelFactory {
                        initializer {
                            PhotoViewModel(repositories.reinforcement,
                                IosPhotoFiles(repositories.reinforcement, photoPicker.cameraAvailable),
                                SavedStateHandle(), PhotoNavigator())
                        }
                    }
                    ViewModelProvider.create(store, factory)[PhotoViewModel::class]
                }
                DisposableEffect(store) { onDispose { store.clear() } }
                IosPhotoRoute(viewModel, photoPicker) { photoDialog.value = false }
            }
        }
    }
}
