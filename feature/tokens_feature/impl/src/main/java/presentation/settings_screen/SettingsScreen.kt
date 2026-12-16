package presentation.settings_screen

import androidx.compose.runtime.Composable
import presentation.tokens_screen.AndroidCountDialog
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cerebus.tokens.feature.tokens_feature.R
import java.util.Calendar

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
    val text = settingsScreenText(Calendar.getInstance().get(Calendar.YEAR))
    SharedSettingsScreen(state, onAction, text, painterResource(R.drawable.me1), modifier)
}

internal const val SETTINGS_COUNT_TAG = "settings-token-count"
internal const val SETTINGS_COLOR_TAG = "settings-token-color"
