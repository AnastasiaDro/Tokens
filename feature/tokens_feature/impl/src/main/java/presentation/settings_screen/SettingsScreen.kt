package presentation.settings_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
    onNavigate: (SettingsNavigator.Destination) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnNavigate by rememberUpdatedState(onNavigate)
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { currentOnNavigate(it) }
        onDispose { binding.close() }
    }
    SettingsScreen(state = state, onAction = viewModel::onAction)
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
        reinforcement = stringResource(R.string.reinforcement_image),
        about = stringResource(R.string.aboutAppTitle),
        youtube = stringResource(R.string.youtube_link),
        otherApps = stringResource(R.string.other_apps),
        description = stringResource(R.string.aboutAppText, years),
        loading = stringResource(CoreR.string.storage_loading),
        readRetry = stringResource(CoreR.string.storage_read_error),
        writeRetry = stringResource(CoreR.string.storage_write_error),
    )
    SharedSettingsScreen(state, onAction = { action ->
        when (action) {
            SharedSettingsAction.SelectCountClicked -> onAction(SettingsAction.SelectCountClicked)
            SharedSettingsAction.SelectColorClicked -> onAction(SettingsAction.SelectColorClicked)
            is SharedSettingsAction.AnimationChanged -> onAction(SettingsAction.AnimationChanged(action.enabled))
            is SharedSettingsAction.SoundChanged -> onAction(SettingsAction.SoundChanged(action.enabled))
            is SharedSettingsAction.ReinforcementChanged -> onAction(SettingsAction.ReinforcementChanged(action.enabled))
            SharedSettingsAction.RetryClicked -> onAction(SettingsAction.RetryClicked)
            SharedSettingsAction.YoutubeClicked -> onAction(SettingsAction.YoutubeClicked)
            SharedSettingsAction.OtherAppsClicked -> onAction(SettingsAction.OtherAppsClicked)
        }
    }, text = text, author = painterResource(R.drawable.me1), modifier = modifier)
}

internal const val SETTINGS_COUNT_TAG = "settings-token-count"
internal const val SETTINGS_COLOR_TAG = "settings-token-color"
private const val CAREER_START_YEAR = 2013
private const val NO_EXPERIENCE_YEARS = 0
