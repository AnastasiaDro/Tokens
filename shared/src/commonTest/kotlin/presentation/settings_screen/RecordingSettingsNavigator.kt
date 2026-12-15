package presentation.settings_screen

/** One instance per ViewModel; only the active Route supplies the current navigation environment. */
class RecordingSettingsNavigator : SettingsNavigator {
    sealed interface Destination {
        data object Back : Destination
        data class SelectCount(val count: Int) : Destination
        data object SelectColor : Destination
        data object Youtube : Destination
        data object OtherApps : Destination
    }

    private var binding: Binding? = null

    override fun back() { navigate(Destination.Back) }
    override fun selectCount(count: Int) { navigate(Destination.SelectCount(count)) }
    override fun selectColor() { navigate(Destination.SelectColor) }
    override fun youtube() { navigate(Destination.Youtube) }
    override fun otherApps() { navigate(Destination.OtherApps) }

    fun bind(onNavigate: (Destination) -> Unit): AutoCloseable {
        val current = Binding(onNavigate)
        binding = current
        return AutoCloseable {
            // Disposing an old composition must not detach a newer navigation environment.
            if (binding === current) binding = null
        }
    }

    override fun bindLinks(openLink: (navigation.SettingsLink) -> Unit) = AutoCloseable {}

    private fun navigate(destination: Destination) {
        binding?.onNavigate?.invoke(destination)
    }

    private class Binding(val onNavigate: (Destination) -> Unit)
}
