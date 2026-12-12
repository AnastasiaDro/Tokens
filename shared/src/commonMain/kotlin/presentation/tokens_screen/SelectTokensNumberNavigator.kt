package presentation.tokens_screen

class SelectTokensNumberNavigator {
    private var binding: Binding? = null

    internal fun cancel() {
        binding?.closeDialog?.invoke()
    }

    internal fun bind(closeDialog: () -> Unit): AutoCloseable {
        val current = Binding(closeDialog)
        binding = current
        return AutoCloseable { if (binding === current) binding = null }
    }

    private class Binding(val closeDialog: () -> Unit)
}
