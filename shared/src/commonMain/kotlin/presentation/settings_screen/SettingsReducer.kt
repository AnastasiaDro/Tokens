package presentation.settings_screen

object SettingsReducer {
    fun SettingsUiState.observed(observation: SettingsObservation): SettingsUiState {
        val loaded = observation.snapshot?.let { snapshotLoaded(it) } ?: this
        return loaded.copy(loading = observation.loading, readFailure = observation.readFailure)
    }

    fun SettingsUiState.snapshotLoaded(snapshot: SettingsSnapshot): SettingsUiState = copy(
        tokens = snapshot.tokens,
        effects = snapshot.effects,
        reinforcement = snapshot.reinforcement,
        loading = false,
        readFailure = false,
    )

    fun SettingsUiState.keepScreenOnDialogOpened(): SettingsUiState = copy(keepScreenOnDialogOpen = true)

    fun SettingsUiState.keepScreenOnDialogClosed(): SettingsUiState =
        copy(keepScreenOnDialogOpen = false, keepScreenOnSaveFailed = false)

    fun SettingsUiState.keepScreenOnSaveFinished(succeeded: Boolean): SettingsUiState =
        if (succeeded) writeSucceeded().keepScreenOnDialogClosed()
        else writeSucceeded().copy(keepScreenOnSaveFailed = true)

    fun SettingsUiState.writeStarted(): SettingsUiState = copy(saving = true, writeFailure = false)
    fun SettingsUiState.writeSucceeded(): SettingsUiState = copy(saving = false, writeFailure = false)
    fun SettingsUiState.writeFailed(): SettingsUiState = copy(saving = false, writeFailure = true)
}
