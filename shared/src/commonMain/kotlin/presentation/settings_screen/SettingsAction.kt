package presentation.settings_screen

sealed interface SettingsAction {
    data object BackClicked : SettingsAction
    data object SelectCountClicked : SettingsAction
    data object SelectColorClicked : SettingsAction
    data class AnimationChanged(val enabled: Boolean) : SettingsAction
    data class KeepBoardScreenOnChanged(val enabled: Boolean) : SettingsAction
    data class SoundChanged(val enabled: Boolean) : SettingsAction
    data class ReinforcementChanged(val enabled: Boolean) : SettingsAction
    data object RetryClicked : SettingsAction
    data object YoutubeClicked : SettingsAction
    data object OtherAppsClicked : SettingsAction
}
