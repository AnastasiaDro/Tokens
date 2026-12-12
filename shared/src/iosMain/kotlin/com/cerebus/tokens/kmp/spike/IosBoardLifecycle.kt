package com.cerebus.tokens.kmp.spike

/** Scene and navigation state are independent of when the board content enters composition. */
internal class IosBoardLifecycle {
    private var foreground = false
    private var visibleEntry: String? = null
    private var binding: Binding? = null
    private var active: Binding? = null

    fun bind(entry: String, start: () -> Unit, stop: () -> Unit): AutoCloseable {
        val current = Binding(entry, start, stop)
        binding = current
        updateActiveBinding()
        return AutoCloseable {
            if (binding === current) {
                binding = null
                updateActiveBinding()
            }
        }
    }

    fun sceneChanged(active: Boolean) {
        foreground = active
        updateActiveBinding()
    }

    fun destinationChanged(boardEntry: String?) {
        visibleEntry = boardEntry
        updateActiveBinding()
    }

    private fun updateActiveBinding() {
        val next = binding?.takeIf { foreground && it.entry == visibleEntry }
        if (active === next) return
        active?.stop?.invoke()
        active = next
        next?.start?.invoke()
    }

    private class Binding(val entry: String, val start: () -> Unit, val stop: () -> Unit)
}
