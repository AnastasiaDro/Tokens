package com.cerebus.tokens.kmp.ios

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.cerebus.tokens.kmp.ui.TokensSharedApp
import navigation.AppNavigationHost
import org.koin.compose.KoinIsolatedContext
import org.koin.core.KoinApplication

@Composable
internal fun IosNavHost(application: KoinApplication, lifecycle: IosBoardLifecycle) {
    TokensSharedApp {
        val nav = rememberNavController()
        DisposableEffect(nav, lifecycle) {
            val attachment = lifecycle.attach(nav)
            onDispose { attachment.close() }
        }
        AppNavigationHost(nav) {
            KoinIsolatedContext(application) {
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
                ) { iosTokensGraph(nav, lifecycle) }
            }
        }
    }
}

private const val SETTINGS_TRANSITION_MILLIS = 200
private const val BOARD_SLIDE_FRACTION = 0.3f
