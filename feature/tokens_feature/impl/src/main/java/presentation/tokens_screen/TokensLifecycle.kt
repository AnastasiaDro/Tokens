package presentation.tokens_screen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import org.koin.core.context.GlobalContext

/** Effects belong to this back-stack entry, never to rendering or repository emissions alone. */
@Composable
internal fun TokensLifecycle(viewModel: TokensViewModel) {
    val owner = LocalLifecycleOwner.current
    val window = LocalContext.current.findActivity()?.window
    val sound = remember(viewModel) { GlobalContext.get().get<WinSoundOutput>() }
    var lastCelebration by remember(viewModel) { mutableLongStateOf(WinEffectsState.NO_CELEBRATION_ID) }
    DisposableEffect(owner, viewModel, sound, window) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onStart()
                Lifecycle.Event.ON_STOP -> {
                    window?.clearFlags(FLAG_KEEP_SCREEN_ON)
                    viewModel.onStop()
                    sound.stop()
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            window?.clearFlags(FLAG_KEEP_SCREEN_ON)
            viewModel.onStop()
            sound.stop()
        }
    }
    LaunchedEffect(owner, viewModel, sound, window) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var keepScreenOn = false
            viewModel.state.collect { state ->
                if (keepScreenOn != state.shouldKeepScreenOn) {
                    keepScreenOn = state.shouldKeepScreenOn
                    if (keepScreenOn) window?.addFlags(FLAG_KEEP_SCREEN_ON)
                    else window?.clearFlags(FLAG_KEEP_SCREEN_ON)
                }
                val transition = state.effects.soundTransition(lastCelebration)
                lastCelebration = transition.lastCelebrationId
                when (transition.command) {
                    WinSoundCommand.Play -> sound.play()
                    WinSoundCommand.Stop -> sound.stop()
                    WinSoundCommand.KeepPlaying -> Unit
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
