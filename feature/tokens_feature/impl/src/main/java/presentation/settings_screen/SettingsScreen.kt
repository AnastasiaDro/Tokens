package presentation.settings_screen

import androidx.compose.runtime.Composable
import presentation.tokens_screen.AndroidCountDialog
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cerebus.tokens.feature.tokens_feature.R
import java.util.Calendar
import com.cerebus.tokens.core.ui.R as CoreR

@Composable
internal fun SettingsRoute(
    viewModel: SettingsViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BindSettingsLinks(viewModel.navigator, androidSettingsLinks())
    SettingsScreen(state = state, onAction = viewModel::onAction)
    val dialog by viewModel.countDialog.collectAsStateWithLifecycle()
    val color by viewModel.colorDialog.collectAsStateWithLifecycle()
    dialog?.let { AndroidCountDialog(it) { action -> viewModel.onAction(SettingsAction.CountDialog(action)) } }
    color?.let { AndroidColorDialog(it) { action -> viewModel.onAction(SettingsAction.ColorDialog(action)) } }
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val yearsOfExperience = (Calendar.getInstance().get(Calendar.YEAR) - CAREER_START_YEAR)
        .coerceAtLeast(NO_EXPERIENCE_YEARS)
    val years = pluralStringResource(R.plurals.years_of_experience,
        yearsOfExperience, yearsOfExperience)
    val text = SettingsScreenText(
        title = stringResource(R.string.settings),
        count = stringResource(R.string.changeChips),
        change = stringResource(CoreR.string.change),
        color = stringResource(R.string.settings_tokens_color),
        select = stringResource(R.string.select_button_text),
        animation = stringResource(R.string.settings_animation),
        sound = stringResource(R.string.settings_sound),
        keepBoardScreenOn = stringResource(R.string.keep_board_screen_on),
        reinforcement = stringResource(R.string.reinforcement_image),
        about = stringResource(R.string.aboutAppTitle),
        youtube = stringResource(R.string.youtube_link),
        otherApps = stringResource(R.string.other_apps),
        description = stringResource(R.string.aboutAppText, years),
        loading = stringResource(CoreR.string.storage_loading),
        readRetry = stringResource(CoreR.string.storage_read_error),
        writeRetry = stringResource(CoreR.string.storage_write_error),
    )
    SharedSettingsScreen(state, onAction, text, painterResource(R.drawable.me1), modifier)
}

internal const val SETTINGS_COUNT_TAG = "settings-token-count"
internal const val SETTINGS_COLOR_TAG = "settings-token-color"
private const val CAREER_START_YEAR = 2013
private const val NO_EXPERIENCE_YEARS = 0
