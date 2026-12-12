package presentation.settings_screen

import domain.models.TokenColorSettings
import presentation.state.SaveState

internal object ColorReducer {
    fun ColorUiState.readStarted() = copy(loading = true, readError = false)
    fun ColorUiState.loaded(settings: TokenColorSettings) = copy(
        color = color ?: settings.color,
        recentColors = settings.recentColors,
        loading = false,
        readError = false,
    )
    fun ColorUiState.readFailed() = copy(loading = false, readError = true)
    fun ColorUiState.selected(color: Int) = copy(color = color, save = SaveState.IDLE)
    fun ColorUiState.writeStarted() = copy(save = SaveState.SAVING)
    fun ColorUiState.writeSucceeded() = copy(save = SaveState.SAVED)
    fun ColorUiState.writeFailed() = copy(save = SaveState.ERROR)
}
