package presentation.settings_screen

sealed interface SharedSettingsAction {
    data object SelectCountClicked : SharedSettingsAction
    data object SelectColorClicked : SharedSettingsAction
    data class AnimationChanged(val enabled: Boolean) : SharedSettingsAction
    data class SoundChanged(val enabled: Boolean) : SharedSettingsAction
    data class ReinforcementChanged(val enabled: Boolean) : SharedSettingsAction
    data object RetryClicked : SharedSettingsAction
    data object YoutubeClicked : SharedSettingsAction
    data object OtherAppsClicked : SharedSettingsAction
}
