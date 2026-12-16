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
import org.jetbrains.compose.resources.stringResource
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import presentation.settings_screen.SettingsAction
import presentation.settings_screen.settingsScreenText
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
    val text = settingsScreenText(year)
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
        uriHandler.openUri(link.url)
    }
}

private val BACK_ICON_SIZE = 32.sp
private const val YEAR_FORMAT = "yyyy"
private const val CURRENT_YEAR_FALLBACK = 2026
