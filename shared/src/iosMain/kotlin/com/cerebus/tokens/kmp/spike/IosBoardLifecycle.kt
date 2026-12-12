package com.cerebus.tokens.kmp.spike

/** A transition can compose both screens. Only the current destination owns board effects. */
internal class IosBoardLifecycle(
    private val start: () -> Unit,
    private val stop: () -> Unit,
) {
    private var foreground = false
    private var board = false

    fun sceneChanged(active: Boolean) {
        if (foreground == active) return
        foreground = active
        if (board) {
            if (active) start() else stop()
        }
    }

    fun destinationChanged(isBoard: Boolean, isBoardUnderDialog: Boolean = false) {
        val boardVisible = isBoard || isBoardUnderDialog
        if (board == boardVisible) return
        board = boardVisible
        // SettingsClicked already stops the controller before navigating.
        if (board && foreground) start()
    }

    fun detach() {
        if (board && foreground) stop()
        board = false
    }
}
