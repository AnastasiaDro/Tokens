package presentation.settings_screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cerebus.tokens.kmp.spike.SharedTokensColors
import presentation.isIosTabletWindow
import presentation.state.StorageFailure

data class SettingsScreenText(
    val title: String,
    val count: String,
    val change: String,
    val color: String,
    val select: String,
    val animation: String,
    val sound: String,
    val reinforcement: String,
    val about: String,
    val youtube: String,
    val otherApps: String,
    val description: String,
    val loading: String,
    val readRetry: String,
    val writeRetry: String,
)

@Composable
fun SharedSettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    text: SettingsScreenText,
    author: Painter,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
) {
    SettingsScreenContent(state, onAction, text, author, modifier, navigationIcon)
}

@Composable
internal fun SharedSettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    text: SettingsScreenText,
    author: Painter,
    tabletTypography: Typography,
    navigationIcon: @Composable () -> Unit,
) {
    SettingsScreenContent(state, onAction, text, author, Modifier, navigationIcon, tabletTypography)
}

@Composable
private fun SettingsScreenContent(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    text: SettingsScreenText,
    author: Painter,
    modifier: Modifier,
    navigationIcon: (@Composable () -> Unit)?,
    tabletTypography: Typography? = null,
) {
    BoxWithConstraints(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = SETTINGS_HORIZONTAL_PADDING, vertical = SETTINGS_VERTICAL_PADDING),
    ) {
        val tablet = isIosTabletWindow(maxWidth + SETTINGS_HORIZONTAL_PADDING * PADDING_SIDES,
            maxHeight + SETTINGS_VERTICAL_PADDING * PADDING_SIDES)
        if (tabletTypography != null && navigationIcon != null && tablet) {
            MaterialTheme(typography = tabletTypography) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(SETTINGS_PANE_GAP)) {
                    Box(Modifier.weight(PANE_WEIGHT).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SettingsControls(state, onAction, text, COMPACT_CONTROL_SPACING, COMPACT_SWITCH_PADDING,
                                NO_TITLE_PADDING, navigationIcon)
                        }
                    }
                    Column(Modifier.weight(PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                        AboutApp(onAction, text, author)
                    }
                }
            }
            return@BoxWithConstraints
        }
        val wideLayout = maxWidth >= TWO_COLUMN_MIN_WIDTH
        val controlSpacing = if (wideLayout) COMPACT_CONTROL_SPACING else REGULAR_CONTROL_SPACING
        val switchPadding = if (wideLayout) COMPACT_SWITCH_PADDING else controlSpacing
        val titleStartPadding = if (navigationIcon != null) BACK_BUTTON_SIZE else NO_TITLE_PADDING
        if (wideLayout) {
            Row(horizontalArrangement = Arrangement.spacedBy(SETTINGS_PANE_GAP)) {
                Column(Modifier.weight(PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                    SettingsControls(state, onAction, text, controlSpacing, switchPadding, titleStartPadding)
                }
                Column(Modifier.weight(PANE_WEIGHT).verticalScroll(rememberScrollState())) {
                    AboutApp(onAction, text, author)
                }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
                SettingsControls(state, onAction, text, controlSpacing, switchPadding, titleStartPadding)
                AboutApp(onAction, text, author)
            }
        }
        if (navigationIcon != null) {
            Box(Modifier.align(Alignment.TopStart).size(BACK_BUTTON_SIZE), contentAlignment = Alignment.Center) {
                navigationIcon()
            }
        }
    }
}

@Composable
private fun SettingsControls(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    text: SettingsScreenText,
    verticalSpacing: Dp,
    switchPadding: Dp,
    titleStartPadding: Dp,
    navigationIcon: (@Composable () -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing)) {
        if (navigationIcon != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(BACK_BUTTON_SIZE), contentAlignment = Alignment.Center) {
                    navigationIcon()
                }
                SectionTitle(text.title, Modifier.weight(SETTINGS_LABEL_WEIGHT), verticalSpacing)
            }
        } else {
            SectionTitle(text.title,
                Modifier.fillMaxWidth().padding(start = titleStartPadding), verticalSpacing)
        }
        when {
            state.error != null -> Button(
                onClick = { onAction(SettingsAction.RetryClicked) },
                enabled = !state.saving && !state.loading,
            ) {
                Text(if (state.error == StorageFailure.READ) text.readRetry else text.writeRetry)
            }
            state.loading -> Text(text.loading)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
            Text(text.count, Modifier.weight(SETTINGS_LABEL_WEIGHT),
                style = MaterialTheme.typography.bodyLarge)
            Text(state.count?.toString().orEmpty(), Modifier.testTag(SETTINGS_COUNT_TAG),
                style = MaterialTheme.typography.bodyLarge)
            SettingsActionButton(text.change, state.editable) {
                onAction(SettingsAction.SelectCountClicked)
            }
        }
        HorizontalDivider(color = SharedTokensColors.Divider)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
            Text(text.color, Modifier.weight(SETTINGS_LABEL_WEIGHT),
                style = MaterialTheme.typography.bodyLarge)
            state.color?.let {
                Surface(Modifier.size(COLOR_PREVIEW_SIZE).testTag(SETTINGS_COLOR_TAG),
                    shape = CircleShape, color = Color(it)) {}
            }
            SettingsActionButton(text.select, state.editable) {
                onAction(SettingsAction.SelectColorClicked)
            }
        }
        HorizontalDivider(color = SharedTokensColors.Divider)
        SettingsSwitchRow(text.animation, state.effects?.animation,
            state.editable, { onAction(SettingsAction.AnimationChanged(it)) },
            ANIMATION_SWITCH_TAG, switchPadding)
        SettingsSwitchRow(text.sound, state.effects?.sound,
            state.editable, { onAction(SettingsAction.SoundChanged(it)) },
            SOUND_SWITCH_TAG, switchPadding)
        SettingsSwitchRow(text.reinforcement, state.reinforcement?.enabled,
            state.editable, { onAction(SettingsAction.ReinforcementChanged(it)) },
            PHOTO_SWITCH_TAG, switchPadding)
    }
}

@Composable
private fun SettingsActionButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val actionColor = MaterialTheme.colorScheme.primary
    TextButton(onClick = onClick, enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = actionColor,
            disabledContentColor = actionColor)) {
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline))
    }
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
    Row(Modifier.fillMaxWidth().then(
        if (checked != null) Modifier.toggleable(checked, enabled = enabled, role = Role.Switch,
            onValueChange = onCheckedChange) else Modifier,
    ).padding(vertical = verticalSpacing),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CONTROL_HORIZONTAL_SPACING)) {
        Text(title, Modifier.weight(SETTINGS_LABEL_WEIGHT), style = MaterialTheme.typography.bodyLarge)
        if (checked == null) {
            Spacer(Modifier.size(width = SWITCH_WIDTH, height = SWITCH_HEIGHT))
        } else {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled,
                modifier = Modifier.testTag(tag), colors = SwitchDefaults.colors(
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
private fun AboutApp(onAction: (SettingsAction) -> Unit, text: SettingsScreenText, author: Painter) {
    Column(verticalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
        SectionTitle(text.about)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SETTINGS_SPACING)) {
            Image(author, contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(AUTHOR_PHOTO_SIZE).clip(CircleShape))
            Column {
                TextButton(onClick = { onAction(SettingsAction.YoutubeClicked) }) {
                    Text(text.youtube,
                        style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline))
                }
                TextButton(onClick = { onAction(SettingsAction.OtherAppsClicked) }) {
                    Text(text.otherApps,
                        style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline))
                }
            }
        }
        Text(text.description, style = MaterialTheme.typography.bodyLarge)
    }
}

internal const val SETTINGS_COUNT_TAG = "settings-token-count"
internal const val SETTINGS_COLOR_TAG = "settings-token-color"
internal const val ANIMATION_SWITCH_TAG = "settings-animation"
internal const val SOUND_SWITCH_TAG = "settings-sound"
internal const val PHOTO_SWITCH_TAG = "settings-photo"
private val SETTINGS_HORIZONTAL_PADDING = 12.dp
private val SETTINGS_VERTICAL_PADDING = 4.dp
private val SETTINGS_PANE_GAP = 12.dp
private val SETTINGS_SPACING = 12.dp
private val COMPACT_CONTROL_SPACING = 4.dp
private val COMPACT_SWITCH_PADDING = 0.dp
private val REGULAR_CONTROL_SPACING = 8.dp
private val CONTROL_HORIZONTAL_SPACING = 8.dp
private val COLOR_PREVIEW_SIZE = 20.dp
private val SWITCH_WIDTH = 52.dp
private val SWITCH_HEIGHT = 32.dp
private val SECTION_TITLE_HORIZONTAL_PADDING = 8.dp
private val AUTHOR_PHOTO_SIZE = 80.dp
private val TWO_COLUMN_MIN_WIDTH = 600.dp
private val BACK_BUTTON_SIZE = 48.dp
private val NO_TITLE_PADDING = 0.dp
private const val SETTINGS_LABEL_WEIGHT = 1f
private const val PANE_WEIGHT = 1f
private const val PADDING_SIDES = 2
