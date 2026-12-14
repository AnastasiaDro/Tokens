package presentation.tokens_screen

import presentation.tokens_screen.WinEffectsState.Companion.NO_CELEBRATION_ID
import kotlin.test.Test
import kotlin.test.assertEquals

class WinSoundTransitionTest {
    @Test fun initialAndResetStatesStopWithoutConsumingAWin() {
        assertEquals(WinSoundTransition(NO_CELEBRATION_ID, WinSoundCommand.Stop), stopped.soundTransition(NO_CELEBRATION_ID))
        assertEquals(WinSoundTransition(FIRST_WIN, WinSoundCommand.Stop), stopped.soundTransition(FIRST_WIN))
        assertEquals(WinSoundTransition(FIRST_WIN, WinSoundCommand.Stop), stopped.copy(isSoundPlaying = true).soundTransition(FIRST_WIN))
    }

    @Test fun animationChangesDoNotReplaySoundForTheSameVictory() {
        val win = WinEffectsState(isAnimationRunning = false, isSoundPlaying = true, FIRST_WIN)
        val play = win.soundTransition(NO_CELEBRATION_ID)
        assertEquals(WinSoundTransition(FIRST_WIN, WinSoundCommand.Play), play)
        assertEquals(
            WinSoundTransition(FIRST_WIN, WinSoundCommand.KeepPlaying),
            win.copy(isAnimationRunning = true).soundTransition(play.lastCelebrationId),
        )
    }

    @Test fun silentVictoryConsumesItsIdAndDoesNotPlayWhenSoundBecomesEnabled() {
        val win = WinEffectsState(isAnimationRunning = true, isSoundPlaying = false, FIRST_WIN)
        val stop = win.soundTransition(NO_CELEBRATION_ID)
        assertEquals(WinSoundTransition(FIRST_WIN, WinSoundCommand.Stop), stop)
        assertEquals(
            WinSoundTransition(FIRST_WIN, WinSoundCommand.KeepPlaying),
            win.copy(isSoundPlaying = true).soundTransition(stop.lastCelebrationId),
        )
    }

    @Test fun stoppingAndResubscribingDoesNotReplayButNextVictoryPlays() {
        val win = WinEffectsState(isAnimationRunning = true, isSoundPlaying = true, FIRST_WIN)
        val play = win.soundTransition(NO_CELEBRATION_ID)
        val stop = stopped.soundTransition(play.lastCelebrationId)
        val replay = win.soundTransition(stop.lastCelebrationId)
        assertEquals(listOf(WinSoundCommand.Play, WinSoundCommand.Stop, WinSoundCommand.KeepPlaying),
            listOf(play.command, stop.command, replay.command))
        assertEquals(
            WinSoundTransition(SECOND_WIN, WinSoundCommand.Play),
            win.copy(celebrationId = SECOND_WIN).soundTransition(replay.lastCelebrationId),
        )
    }

    @Test fun nextVictoryCanPlayWithoutResetAndAnotherOwnerStartsIndependently() {
        val win = WinEffectsState(isAnimationRunning = true, isSoundPlaying = true, FIRST_WIN)
        val owner = win.soundTransition(NO_CELEBRATION_ID)
        val next = win.copy(celebrationId = SECOND_WIN).soundTransition(owner.lastCelebrationId)
        assertEquals(WinSoundTransition(SECOND_WIN, WinSoundCommand.Play), next)
        assertEquals(owner, win.soundTransition(NO_CELEBRATION_ID))
    }

    private companion object {
        const val FIRST_WIN = 1L
        const val SECOND_WIN = 2L
        val stopped = WinEffectsState(isAnimationRunning = false, isSoundPlaying = false)
    }
}
