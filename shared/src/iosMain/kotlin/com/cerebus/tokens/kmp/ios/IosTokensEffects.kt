package com.cerebus.tokens.kmp.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import platform.UIKit.UIApplication
import presentation.tokens_screen.TokensViewModel
import presentation.tokens_screen.WinEffectsState
import presentation.tokens_screen.WinSoundCommand
import presentation.tokens_screen.soundTransition

@Composable
internal fun IosTokensEffects(entry: String, viewModel: TokensViewModel, lifecycle: IosBoardLifecycle) {
    val sound = remember(viewModel) { IosWinSoundPlayer() }
    LaunchedEffect(entry, viewModel, lifecycle, sound) {
        bindIosTokensEffects(entry, viewModel, lifecycle, sound::play, sound::stop) { enabled ->
            UIApplication.sharedApplication.idleTimerDisabled = enabled
        }.use {
            awaitCancellation()
        }
    }
}

/** The binding owns the last ID across active intervals and the collector only while active. */
internal fun CoroutineScope.bindIosTokensEffects(
    entry: String,
    viewModel: TokensViewModel,
    lifecycle: IosBoardLifecycle,
    play: () -> Unit,
    stop: () -> Unit,
    keepScreenOn: (Boolean) -> Unit = {},
): AutoCloseable {
    var lastCelebration = WinEffectsState.NO_CELEBRATION_ID
    var observation: Job? = null
    var screenOn = false
    return lifecycle.bind(entry, start = {
        viewModel.onStart()
        observation = launch {
            viewModel.state.collect { state ->
                if (screenOn != state.shouldKeepScreenOn) {
                    screenOn = state.shouldKeepScreenOn
                    keepScreenOn(screenOn)
                }
                val transition = state.effects.soundTransition(lastCelebration)
                lastCelebration = transition.lastCelebrationId
                when (transition.command) {
                    WinSoundCommand.Play -> play()
                    WinSoundCommand.Stop -> stop()
                    WinSoundCommand.KeepPlaying -> Unit
                }
            }
        }
    }, stop = {
        observation?.cancel()
        observation = null
        if (screenOn) {
            screenOn = false
            keepScreenOn(false)
        }
        viewModel.onStop()
        stop()
    })
}
