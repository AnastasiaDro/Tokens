package presentation.settings_screen

import presentation.state.SaveState

data class ColorUiState(
    val color: Int? = null,
    val loading: Boolean = true,
    val readError: Boolean = false,
    val save: SaveState = SaveState.IDLE,
    // Confirmed colors only, newest first.
    val recentColors: List<Int> = emptyList(),
    val reserveErrorSpace: Boolean = false,
) {
    val cancellable: Boolean get() = save != SaveState.SAVING && save != SaveState.SAVED
    val editable: Boolean get() = color != null && !loading && !readError && cancellable
}

sealed interface ColorAction {
    data class Select(val color: Int) : ColorAction
    data object Confirm : ColorAction
    data object Cancel : ColorAction
    data object RetryRead : ColorAction
}
