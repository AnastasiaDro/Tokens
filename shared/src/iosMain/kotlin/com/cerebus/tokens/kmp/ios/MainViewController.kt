package com.cerebus.tokens.kmp.ios

import navigation.AppNavigationHost
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.ComposeUIViewController
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.cerebus.tokens.kmp.ui.TokensSharedApp
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import di.colorDialogViewModel
import di.countDialogViewModel
import di.photoDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable
import navigation.photoDestination
import navigation.tokensDestinations
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import presentation.state.TokensObservationSource
import presentation.tokens_screen.TokensRoute

fun mainViewController() = IosApp.createViewController()

fun iosAppOnStart() = IosApp.onStart()

fun iosAppOnStop() = IosApp.onStop()

@Serializable internal data object Board
@Serializable internal data object Settings
@Serializable internal data class IosCountDestination(val count: Int)
@Serializable internal data object IosColorDestination
@Serializable internal data object IosPhotoDestination

private const val SETTINGS_TRANSITION_MILLIS = 200
private const val BOARD_SLIDE_FRACTION = 0.3f

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var boardNav: NavHostController? = null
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
        TokensSharedApp {
            val nav = rememberNavController()
            DisposableEffect(nav) {
                boardNav = nav
                val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
                    if (boardNav === nav) lifecycle.destinationChanged(controller)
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
            AppNavigationHost(nav) {
                KoinIsolatedContext(settingsKoinApplication) {
                    // Explicit slides keep the interactive back gesture without the default blackout layer.
                    NavHost(
                        nav,
                        startDestination = Board,
                        enterTransition = {
                            slideIntoContainer(SlideDirection.Start, tween(SETTINGS_TRANSITION_MILLIS, easing = LinearEasing))
                        },
                        exitTransition = {
                            slideOutOfContainer(SlideDirection.Start, tween(SETTINGS_TRANSITION_MILLIS, easing = LinearEasing)) {
                                (it * BOARD_SLIDE_FRACTION).toInt()
                            }
                        },
                        popEnterTransition = {
                            slideIntoContainer(SlideDirection.End, tween(SETTINGS_TRANSITION_MILLIS, easing = LinearEasing)) {
                                (it * BOARD_SLIDE_FRACTION).toInt()
                            }
                        },
                        popExitTransition = {
                            slideOutOfContainer(SlideDirection.End, tween(SETTINGS_TRANSITION_MILLIS, easing = LinearEasing))
                        },
                    ) {
                        tokensDestinations<Board, Settings, IosCountDestination, IosColorDestination>(
                            nav = nav,
                            settingsRoute = Settings,
                            countRoute = ::IosCountDestination,
                            colorRoute = IosColorDestination,
                            countProperties = IosCountDialogProperties,
                            colorProperties = IosColorDialogProperties,
                            openPhoto = { nav.navigate(IosPhotoDestination) { launchSingleTop = true } },
                            settingsLinks = { iosSettingsLinks() },
                            board = { entry, onNavigate ->
                                val viewModel = tokensViewModel(entry)
                                IosTokensEffects(entry.id, viewModel, lifecycle)
                                TokensRoute(viewModel, onNavigate = onNavigate) { state, onAction ->
                                    IosTokensScreen(state, onAction)
                                }
                            },
                            settings = { entry, onNavigate -> IosSettingsRoute(settingsViewModel(entry), onNavigate) },
                            count = { entry, closeDialog -> IosCountDialog(entry, countDialogViewModel(entry), closeDialog) },
                            color = { entry, closeDialog -> IosColorDialog(colorDialogViewModel(entry), closeDialog) },
                        )
                        photoDestination<IosPhotoDestination>(nav, IosPhotoDialogProperties) { entry, closeDialog ->
                            IosPhotoRoute(photoDialogViewModel(entry), closeDialog)
                        }
                    }
                }
            }
        }
    }
}
