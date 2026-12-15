package com.cerebus.tokens.kmp.ios

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute

/** Scene and navigation state are independent of when the board content enters composition. */
internal class IosBoardLifecycle {
    private var foreground = false
    private var visibleEntry: String? = null
    private var binding: Binding? = null
    private var active: Binding? = null
    private var navigationAttachment: Any? = null

    fun attach(nav: NavController): AutoCloseable {
        val attachment = Any()
        navigationAttachment = attachment
        val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
            if (navigationAttachment === attachment) destinationChanged(controller)
        }
        nav.addOnDestinationChangedListener(listener)
        return AutoCloseable {
            nav.removeOnDestinationChangedListener(listener)
            if (navigationAttachment === attachment) {
                navigationAttachment = null
                destinationChanged(null)
            }
        }
    }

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

    fun destinationChanged(nav: NavController) {
        val destination = nav.currentDestination
        val board = when {
            destination?.hasRoute<Board>() == true -> nav.currentBackStackEntry
            destination?.hasRoute<IosCountDestination>() == true ||
                destination?.hasRoute<IosPhotoDestination>() == true ->
                nav.previousBackStackEntry?.takeIf { it.destination.hasRoute<Board>() }
            else -> null
        }
        destinationChanged(board?.id)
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
