package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import presentation.state.StorageFailure
import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.author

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
private fun IosSettingsScreen(state: IosSettingsUiState, onAction: (IosSettingsAction) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = SETTINGS_HORIZONTAL_PADDING, vertical = SETTINGS_VERTICAL_PADDING),
    ) {
        val wideLayout = maxWidth >= TWO_COLUMN_MIN_WIDTH
        val controlSpacing = if (wideLayout) COMPACT_CONTROL_SPACING else REGULAR_CONTROL_SPACING
        val switchPadding = if (wideLayout) COMPACT_SWITCH_PADDING else controlSpacing
        val titleStartPadding = if (wideLayout) NO_TITLE_PADDING else BACK_BUTTON_SIZE
        if (wideLayout) {
            Row(horizontalArrangement = Arrangement.spacedBy(SETTINGS_PANE_GAP)) {
                Column(Modifier.weight(PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                    SettingsControls(state, onAction, controlSpacing, switchPadding, titleStartPadding)
                }
                Column(Modifier.weight(PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                    AboutApp(onAction)
                }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
                SettingsControls(state, onAction, controlSpacing, switchPadding, titleStartPadding)
                AboutApp(onAction)
            }
        }
        IconButton(onClick = { onAction(IosSettingsAction.BackClicked) }, enabled = !state.saving,
            modifier = Modifier.align(Alignment.TopStart)
                .offset(x = if (wideLayout) -BACK_BUTTON_GUTTER else NO_TITLE_PADDING)
                .size(BACK_BUTTON_SIZE).semantics { contentDescription = "Назад" }) {
            Text("‹", color = MaterialTheme.colorScheme.primary,
                fontSize = BACK_ICON_SIZE, lineHeight = BACK_ICON_SIZE)
        }
    }
}

@Composable
private fun SettingsControls(
    state: IosSettingsUiState,
    onAction: (IosSettingsAction) -> Unit,
    verticalSpacing: Dp,
    switchPadding: Dp,
    titleStartPadding: Dp,
) {
    Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing)) {
        SectionTitle("Настройки", Modifier.fillMaxWidth().padding(start = titleStartPadding), verticalSpacing)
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
            horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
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
            horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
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
        SettingsSwitchRow("Анимация при победе", state.effects?.animation, state.editable,
            { onAction(IosSettingsAction.AnimationChanged(it)) }, ANIMATION_SWITCH_TAG, switchPadding)
        SettingsSwitchRow("Звук при победе", state.effects?.sound, state.editable,
            { onAction(IosSettingsAction.SoundChanged(it)) }, SOUND_SWITCH_TAG, switchPadding)
        SettingsSwitchRow("Фото поощрения", state.reinforcement?.enabled, state.editable,
            { onAction(IosSettingsAction.ReinforcementChanged(it)) }, PHOTO_SWITCH_TAG, switchPadding)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier, verticalSpacing: Dp = REGULAR_CONTROL_SPACING) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.background,
        shape = MaterialTheme.shapes.medium) {
        Text(text, Modifier.padding(horizontal = SECTION_TITLE_HORIZONTAL_PADDING, vertical = verticalSpacing),
            style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun AboutApp(onAction: (IosSettingsAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
        SectionTitle("О приложении")
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
            Image(painterResource(Res.drawable.author), contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(AUTHOR_PHOTO_SIZE).clip(CircleShape))
            Column {
                TextButton(onClick = { onAction(IosSettingsAction.YoutubeClicked) }) {
                    Text("Мой YouTube канал", style = MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = TextDecoration.Underline))
                }
                TextButton(onClick = { onAction(IosSettingsAction.OtherAppsClicked) }) {
                    Text("Другие приложения", style = MaterialTheme.typography.bodyLarge.copy(
                        textDecoration = TextDecoration.Underline))
                }
            }
        }
        Text(aboutText(), style = MaterialTheme.typography.bodyLarge)
    }
}

private fun aboutText(): String {
    val year = NSDateFormatter().apply { dateFormat = YEAR_FORMAT }.stringFromDate(NSDate()).toIntOrNull()
        ?: CURRENT_YEAR_FALLBACK
    val experience = (year - CAREER_START_YEAR).coerceAtLeast(NO_EXPERIENCE_YEARS)
    val years = experienceYearsLabel(experience)
    return """Всем привет!
Меня зовут Дрогунова Анастасия. Я - клинический нейро- и патопсихолог и онтогенетический кинезотерапевт. Работаю с детьми с аутизмом уже $years. У меня была мечта - создавать полезные приложения для моей работы. Поэтому я стала изучать мобильную разработку. В 2020-м году я поступила в Школу 21 (бесплатная школа программирования от Сбербанка), и теперь работаю Android-разработчиком. В выходные и по вечерам - продолжаю вести онлайн-занятия. Надеюсь, это простое приложение вам пригодится."""
}

private fun experienceYearsLabel(years: Int): String {
    val lastDigit = years % TEN
    val lastTwoDigits = years % HUNDRED
    val ending = when {
        lastDigit == ONE && lastTwoDigits != ELEVEN -> "год"
        lastDigit in TWO..FOUR && lastTwoDigits !in TWELVE..FOURTEEN -> "года"
        else -> "лет"
    }
    return "$years $ending"
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean?,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    verticalSpacing: Dp,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = verticalSpacing),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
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
internal const val PHOTO_SWITCH_TAG = "ios-settings-photo"
internal const val SETTINGS_COUNT_TAG = "ios-settings-count"
internal const val SETTINGS_COLOR_TAG = "ios-settings-color"
private val SETTINGS_HORIZONTAL_PADDING = 12.dp
private val SETTINGS_VERTICAL_PADDING = 4.dp
private val SETTINGS_PANE_GAP = 12.dp
private val SETTINGS_SPACING = 12.dp
private val COMPACT_CONTROL_SPACING = 4.dp
private val COMPACT_SWITCH_PADDING = 0.dp
private val REGULAR_CONTROL_SPACING = 8.dp
private val CONTROL_HORIZONTAL_SPACING = 8.dp
private val COLOR_PREVIEW_SIZE = 20.dp
private val SECTION_TITLE_HORIZONTAL_PADDING = 8.dp
private val AUTHOR_PHOTO_SIZE = 80.dp
private val TWO_COLUMN_MIN_WIDTH = 600.dp
private val BACK_BUTTON_SIZE = 48.dp
private val BACK_BUTTON_GUTTER = 48.dp
private val BACK_ICON_SIZE = 32.sp
private val NO_TITLE_PADDING = 0.dp
private const val SETTINGS_LABEL_WEIGHT = 1f
private const val PANE_WEIGHT = 1f
private const val YEAR_FORMAT = "yyyy"
private const val CAREER_START_YEAR = 2013
private const val CURRENT_YEAR_FALLBACK = 2026
private const val NO_EXPERIENCE_YEARS = 0
private const val ONE = 1
private const val TWO = 2
private const val FOUR = 4
private const val TEN = 10
private const val ELEVEN = 11
private const val TWELVE = 12
private const val FOURTEEN = 14
private const val HUNDRED = 100
private const val YOUTUBE_URL = "https://www.youtube.com/channel/UCy-bYj7AH7QcmMxWWFklfkg"
private const val OTHER_APPS_URL = "https://hablotech.ru"
