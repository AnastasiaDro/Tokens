package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import presentation.state.StorageFailure

@Composable
internal fun IosSettingsRoute(
    viewModel: IosSettingsViewModel,
    onNavigate: (IosSettingsNavigator.Destination) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val currentOnNavigate by rememberUpdatedState(onNavigate)
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { currentOnNavigate(it) }
        onDispose { binding.close() }
    }
    IosSettingsScreen(state, viewModel::onAction)
}

@Composable
private fun IosSettingsScreen(state: IosSettingsUiState, onAction: (IosSettingsAction) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(SETTINGS_PADDING),
        verticalArrangement = Arrangement.spacedBy(SETTINGS_SPACING),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onAction(IosSettingsAction.BackClicked) }, enabled = !state.saving) {
                Text("‹ Назад")
            }
            Text("Настройки", style = MaterialTheme.typography.titleMedium)
        }
        if (state.loading || state.error != null) {
            TextButton(onClick = { onAction(IosSettingsAction.RetryClicked) },
                enabled = state.error != null && !state.saving) {
                Text(when (state.error) {
                    StorageFailure.READ -> "Не удалось прочитать настройки. Повторить"
                    StorageFailure.WRITE -> "Не удалось сохранить. Повторить"
                    null -> "Загрузка настроек"
                })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
            Text("Кол-во жетонов", modifier = Modifier.weight(SETTINGS_LABEL_WEIGHT),
                style = MaterialTheme.typography.bodyLarge)
            Text(state.count?.toString().orEmpty(), modifier = Modifier.testTag(SETTINGS_COUNT_TAG),
                style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { onAction(IosSettingsAction.SelectCountClicked) },
                enabled = state.editable) {
                Text("Изменить", style = MaterialTheme.typography.bodyLarge.copy(
                    textDecoration = TextDecoration.Underline))
            }
        }
        HorizontalDivider(color = SharedTokensColors.Divider)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
            Text("Цвет жетонов", modifier = Modifier.weight(SETTINGS_LABEL_WEIGHT),
                style = MaterialTheme.typography.bodyLarge)
            state.color?.let {
                Surface(Modifier.size(COLOR_PREVIEW_SIZE).testTag(SETTINGS_COLOR_TAG),
                    shape = CircleShape, color = Color(it)) {}
            }
            TextButton(onClick = { onAction(IosSettingsAction.SelectColorClicked) },
                enabled = state.editable) {
                Text("Выбрать", style = MaterialTheme.typography.bodyLarge.copy(
                    textDecoration = TextDecoration.Underline))
            }
        }
        HorizontalDivider(color = SharedTokensColors.Divider)
        Surface(
            shape = RoundedCornerShape(SETTINGS_CORNER_RADIUS),
            color = SharedTokensColors.MenuSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = SETTINGS_ROW_PADDING)) {
                SettingsSwitchRow("Анимация победы", state.effects?.animation, state.editable,
                    { onAction(IosSettingsAction.AnimationChanged(it)) }, ANIMATION_SWITCH_TAG)
                HorizontalDivider()
                SettingsSwitchRow("Звук победы", state.effects?.sound, state.editable,
                    { onAction(IosSettingsAction.SoundChanged(it)) }, SOUND_SWITCH_TAG)
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean?,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = SETTINGS_ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
        Text(title, modifier = Modifier.weight(SETTINGS_LABEL_WEIGHT),
            style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked == true, onCheckedChange = onCheckedChange,
            enabled = enabled, modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = SharedTokensColors.SwitchThumb,
                checkedTrackColor = SharedTokensColors.SwitchCheckedTrack,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = SharedTokensColors.SwitchThumb,
                uncheckedTrackColor = SharedTokensColors.SwitchUncheckedTrack,
                uncheckedBorderColor = SharedTokensColors.Divider,
                disabledCheckedThumbColor = SharedTokensColors.SwitchThumb,
                disabledCheckedTrackColor = SharedTokensColors.SwitchCheckedTrack,
                disabledCheckedBorderColor = Color.Transparent,
                disabledUncheckedThumbColor = SharedTokensColors.SwitchThumb,
                disabledUncheckedTrackColor = SharedTokensColors.SwitchUncheckedTrack,
                disabledUncheckedBorderColor = SharedTokensColors.Divider,
            ))
    }
}

internal const val ANIMATION_SWITCH_TAG = "ios-settings-animation"
internal const val SOUND_SWITCH_TAG = "ios-settings-sound"
internal const val SETTINGS_COUNT_TAG = "ios-settings-count"
internal const val SETTINGS_COLOR_TAG = "ios-settings-color"
private val SETTINGS_PADDING = 16.dp
private val SETTINGS_SPACING = 12.dp
private val SETTINGS_ROW_PADDING = 12.dp
private val SETTINGS_CORNER_RADIUS = 16.dp
private val COLOR_PREVIEW_SIZE = 20.dp
private const val SETTINGS_LABEL_WEIGHT = 1f
