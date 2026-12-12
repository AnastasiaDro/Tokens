package com.cerebus.tokens.kmp.spike

import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import presentation.settings_screen.SettingsUiState
import presentation.settings_screen.SharedSettingsScreen
import presentation.settings_screen.SharedSettingsAction
import presentation.settings_screen.SettingsScreenText
import tokens.shared.generated.resources.*

@Composable
internal fun IosSettingsRoute(
    viewModel: IosSettingsViewModel,
    onNavigate: (IosSettingsNavigator.Destination) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val currentOnNavigate by rememberUpdatedState(onNavigate)
    val uriHandler = LocalUriHandler.current
    DisposableEffect(viewModel.navigator, uriHandler) {
        val binding = viewModel.navigator.bind { destination ->
            when (destination) {
                IosSettingsNavigator.Destination.Youtube -> uriHandler.openUri(YOUTUBE_URL)
                IosSettingsNavigator.Destination.OtherApps -> uriHandler.openUri(OTHER_APPS_URL)
                else -> currentOnNavigate(destination)
            }
        }
        onDispose { binding.close() }
    }
    IosSettingsScreen(state, viewModel::onAction)
}

@Composable
private fun IosSettingsScreen(state: SettingsUiState, onAction: (IosSettingsAction) -> Unit) {
    val backDescription = stringResource(Res.string.back)
    val year = NSDateFormatter().apply { dateFormat = YEAR_FORMAT }.stringFromDate(NSDate()).toIntOrNull()
        ?: CURRENT_YEAR_FALLBACK
    val experience = (year - CAREER_START_YEAR).coerceAtLeast(NO_EXPERIENCE_YEARS)
    val years = pluralStringResource(Res.plurals.experience_years, experience, experience)
    val text = SettingsScreenText(
        title = stringResource(Res.string.settings_title),
        count = stringResource(Res.string.tokens_count),
        change = stringResource(Res.string.change),
        color = stringResource(Res.string.tokens_color),
        select = stringResource(Res.string.select),
        animation = stringResource(Res.string.win_animation),
        sound = stringResource(Res.string.win_sound),
        reinforcement = stringResource(Res.string.reinforcement_photo),
        about = stringResource(Res.string.about_title),
        youtube = stringResource(Res.string.youtube_channel),
        otherApps = stringResource(Res.string.other_apps),
        description = stringResource(Res.string.about_description, years),
        loading = stringResource(Res.string.settings_loading),
        readRetry = stringResource(Res.string.settings_read_retry),
        writeRetry = stringResource(Res.string.save_retry),
    )
    SharedSettingsScreen(state, onAction = { action ->
        onAction(when (action) {
            SharedSettingsAction.SelectCountClicked -> IosSettingsAction.SelectCountClicked
            SharedSettingsAction.SelectColorClicked -> IosSettingsAction.SelectColorClicked
            is SharedSettingsAction.AnimationChanged -> IosSettingsAction.AnimationChanged(action.enabled)
            is SharedSettingsAction.SoundChanged -> IosSettingsAction.SoundChanged(action.enabled)
            is SharedSettingsAction.ReinforcementChanged -> IosSettingsAction.ReinforcementChanged(action.enabled)
            SharedSettingsAction.RetryClicked -> IosSettingsAction.RetryClicked
            SharedSettingsAction.YoutubeClicked -> IosSettingsAction.YoutubeClicked
            SharedSettingsAction.OtherAppsClicked -> IosSettingsAction.OtherAppsClicked
        })
    }, text = text, author = painterResource(Res.drawable.author), navigationIcon = {
        IconButton(onClick = { onAction(IosSettingsAction.BackClicked) }, enabled = !state.saving,
            modifier = Modifier.semantics { contentDescription = backDescription }) {
            Text("‹", color = MaterialTheme.colorScheme.primary,
                fontSize = BACK_ICON_SIZE, lineHeight = BACK_ICON_SIZE)
        }
    })
}

private val BACK_ICON_SIZE = 32.sp
private const val YEAR_FORMAT = "yyyy"
private const val CAREER_START_YEAR = 2013
private const val CURRENT_YEAR_FALLBACK = 2026
private const val NO_EXPERIENCE_YEARS = 0
private const val YOUTUBE_URL = "https://www.youtube.com/channel/UCy-bYj7AH7QcmMxWWFklfkg"
private const val OTHER_APPS_URL = "https://hablotech.ru"
