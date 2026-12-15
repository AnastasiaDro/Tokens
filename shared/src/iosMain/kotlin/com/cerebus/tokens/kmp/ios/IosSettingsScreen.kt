package com.cerebus.tokens.kmp.ios

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import navigation.SettingsLink
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import presentation.settings_screen.SettingsAction
import presentation.settings_screen.SettingsScreenText
import presentation.settings_screen.SettingsUiState
import presentation.settings_screen.BindSettingsLinks
import presentation.settings_screen.SettingsViewModel
import presentation.settings_screen.SharedSettingsScreen
import tokens.shared.generated.resources.*

@Composable
internal fun IosSettingsRoute(
    viewModel: SettingsViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BindSettingsLinks(viewModel.navigator, iosSettingsLinks())
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.saving,
    ) { /* Keep the destination until the write completes. */ }
    val dialog by viewModel.countDialog.collectAsStateWithLifecycle()
    val color by viewModel.colorDialog.collectAsStateWithLifecycle()
    Box {
        Box(if (dialog == null && color == null) Modifier else Modifier.clearAndSetSemantics { }) {
            IosSettingsScreen(state, viewModel::onAction)
        }
        dialog?.let { IosCountDialog(it) { action -> viewModel.onAction(SettingsAction.CountDialog(action)) } }
        color?.let { IosColorDialog(it) { action -> viewModel.onAction(SettingsAction.ColorDialog(action)) } }
    }
}

@Composable
private fun IosSettingsScreen(state: SettingsUiState, onAction: (SettingsAction) -> Unit) {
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
    SharedSettingsScreen(state, onAction, text, painterResource(Res.drawable.author), navigationIcon = {
        IconButton(onClick = { onAction(SettingsAction.BackClicked) }, enabled = !state.saving,
            modifier = Modifier.semantics { contentDescription = backDescription }) {
            Text("‹", color = MaterialTheme.colorScheme.primary,
                fontSize = BACK_ICON_SIZE, lineHeight = BACK_ICON_SIZE)
        }
    })
}

@Composable
internal fun iosSettingsLinks(): (SettingsLink) -> Unit {
    val uriHandler = LocalUriHandler.current
    return { link ->
        uriHandler.openUri(when (link) {
            SettingsLink.Youtube -> YOUTUBE_URL
            SettingsLink.OtherApps -> OTHER_APPS_URL
        })
    }
}

private val BACK_ICON_SIZE = 32.sp
private const val YEAR_FORMAT = "yyyy"
private const val CAREER_START_YEAR = 2013
private const val CURRENT_YEAR_FALLBACK = 2026
private const val NO_EXPERIENCE_YEARS = 0
private const val YOUTUBE_URL = "https://www.youtube.com/channel/UCy-bYj7AH7QcmMxWWFklfkg"
private const val OTHER_APPS_URL = "https://hablotech.ru"
