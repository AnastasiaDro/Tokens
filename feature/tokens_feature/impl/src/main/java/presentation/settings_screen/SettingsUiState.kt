package presentation.settings_screen

/** Android screen actions; settings state is shared by both platforms. */
sealed interface SettingsAction {
    data object SelectCountClicked : SettingsAction
    data object SelectColorClicked : SettingsAction
    data class AnimationChanged(val enabled: Boolean) : SettingsAction
    data class SoundChanged(val enabled: Boolean) : SettingsAction
    data class ReinforcementChanged(val enabled: Boolean) : SettingsAction
    data object RetryClicked : SettingsAction
    data object YoutubeClicked : SettingsAction
    data object OtherAppsClicked : SettingsAction
}
