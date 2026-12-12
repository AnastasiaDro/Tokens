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
    fun ColorUiState.selected(color: Int) = copy(color = color, save = SaveState.IDLE, reserveErrorSpace = false)
    fun ColorUiState.writeStarted() = copy(save = SaveState.SAVING, reserveErrorSpace = save == SaveState.ERROR)
    fun ColorUiState.writeSucceeded() = copy(save = SaveState.SAVED, reserveErrorSpace = false)
    fun ColorUiState.writeFailed() = copy(save = SaveState.ERROR, reserveErrorSpace = false)
}
