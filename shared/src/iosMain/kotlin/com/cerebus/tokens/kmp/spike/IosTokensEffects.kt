package com.cerebus.tokens.kmp.spike

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import presentation.tokens_screen.TokensViewModel
import presentation.tokens_screen.WinEffectsState

@Composable
internal fun IosTokensEffects(entry: String, viewModel: TokensViewModel, lifecycle: IosBoardLifecycle) {
    val sound = remember(viewModel) { IosWinSoundPlayer() }
    DisposableEffect(entry, viewModel, lifecycle) {
        val binding = lifecycle.bind(entry, viewModel::onStart) {
            viewModel.onStop()
            sound.stop()
        }
        onDispose { binding.close() }
    }
    LaunchedEffect(viewModel, sound) {
        var lastCelebration = WinEffectsState.NO_CELEBRATION_ID
        viewModel.state.collect { state ->
            val effects = state.effects
            if (effects.celebrationId != lastCelebration) {
                lastCelebration = effects.celebrationId
                if (effects.isSoundPlaying) sound.play()
            }
            if (!effects.isSoundPlaying) sound.stop()
        }
    }
}
