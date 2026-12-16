package com.cerebus.tokens.kmp.ios

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSURL
import presentation.tokens_screen.winFanfareUri

/** Plays the bundled fanfare on the UI thread. */
@OptIn(ExperimentalForeignApi::class)
internal class IosWinSoundPlayer {
    private var player: AVAudioPlayer? = null

    fun play() {
        stop()
        val url = NSURL.URLWithString(winFanfareUri()) ?: return
        val nextPlayer = runCatching { AVAudioPlayer(contentsOfURL = url, error = null) }.getOrNull()
            ?: return
        if (!nextPlayer.prepareToPlay() || !nextPlayer.play()) return
        player = nextPlayer
    }

    fun stop() {
        player?.stop()
        player = null
    }
}
