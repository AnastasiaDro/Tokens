package presentation.tokens_screen

enum class WinSoundCommand { Play, Stop, KeepPlaying }

data class WinSoundTransition(val lastCelebrationId: Long, val command: WinSoundCommand)

fun WinEffectsState.soundTransition(lastCelebrationId: Long): WinSoundTransition = when {
    celebrationId == WinEffectsState.NO_CELEBRATION_ID ->
        WinSoundTransition(lastCelebrationId, WinSoundCommand.Stop)
    !isSoundPlaying -> WinSoundTransition(celebrationId, WinSoundCommand.Stop)
    celebrationId == lastCelebrationId -> WinSoundTransition(lastCelebrationId, WinSoundCommand.KeepPlaying)
    else -> WinSoundTransition(celebrationId, WinSoundCommand.Play)
}
