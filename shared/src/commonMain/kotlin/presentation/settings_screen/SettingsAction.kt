package presentation.settings_screen

import presentation.tokens_screen.SelectTokensNumberAction

sealed interface SettingsAction {
    data object BackClicked : SettingsAction
    data object SelectCountClicked : SettingsAction
    data class CountDialog(val action: SelectTokensNumberAction) : SettingsAction
    data class ColorDialog(val action: ColorAction) : SettingsAction
    data object SelectColorClicked : SettingsAction
    data class AnimationChanged(val enabled: Boolean) : SettingsAction
    data class KeepBoardScreenOnChanged(val enabled: Boolean) : SettingsAction
    data object ConfirmKeepScreenOn : SettingsAction
    data object DismissKeepScreenOnDialog : SettingsAction
    data class SoundChanged(val enabled: Boolean) : SettingsAction
    data class ReinforcementChanged(val enabled: Boolean) : SettingsAction
    data object RetryClicked : SettingsAction
    data object YoutubeClicked : SettingsAction
    data object OtherAppsClicked : SettingsAction
}
