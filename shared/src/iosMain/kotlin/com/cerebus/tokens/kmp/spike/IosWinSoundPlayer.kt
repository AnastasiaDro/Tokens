package com.cerebus.tokens.kmp.spike

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSBundle

/** Reuses the Android fanfare bundled with the iOS app. Called from the UI thread. */
@OptIn(ExperimentalForeignApi::class)
internal class IosWinSoundPlayer {
    private var player: AVAudioPlayer? = null

    fun play() {
        stop()
        val url = NSBundle.mainBundle.URLForResource(FANFARE_NAME, FANFARE_EXTENSION) ?: return
        player = AVAudioPlayer(contentsOfURL = url, error = null).also {
            it.prepareToPlay()
            it.play()
        }
    }

    fun stop() {
        player?.stop()
        player = null
    }

    private companion object {
        const val FANFARE_NAME = "fanfare"
        const val FANFARE_EXTENSION = "mp3"
    }
}
