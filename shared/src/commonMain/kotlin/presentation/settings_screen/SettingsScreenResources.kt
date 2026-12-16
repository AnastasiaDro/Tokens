package presentation.settings_screen

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.*

@Composable
fun settingsScreenText(year: Int): SettingsScreenText {
    val experience = (year - CAREER_START_YEAR).coerceAtLeast(NO_EXPERIENCE_YEARS)
    val years = pluralStringResource(Res.plurals.experience_years, experience, experience)
    return SettingsScreenText(
        title = stringResource(Res.string.settings_title),
        count = stringResource(Res.string.tokens_count),
        change = stringResource(Res.string.change),
        color = stringResource(Res.string.tokens_color),
        select = stringResource(Res.string.select),
        animation = stringResource(Res.string.win_animation),
        sound = stringResource(Res.string.win_sound),
        keepBoardScreenOn = stringResource(Res.string.keep_board_screen_on),
        reinforcement = stringResource(Res.string.reinforcement_photo),
        about = stringResource(Res.string.about_title),
        youtube = stringResource(Res.string.youtube_channel),
        otherApps = stringResource(Res.string.other_apps),
        description = stringResource(Res.string.about_description, years),
        loading = stringResource(Res.string.settings_loading),
        readRetry = stringResource(Res.string.settings_read_retry),
        writeRetry = stringResource(Res.string.save_retry),
    )
}

private const val CAREER_START_YEAR = 2013
private const val NO_EXPERIENCE_YEARS = 0
