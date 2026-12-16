package presentation.settings_screen

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.*

@Composable
fun colorDialogText(appearance: ColorDialogAppearance): ColorDialogText = ColorDialogText(
    title = stringResource(Res.string.color_title),
    brightness = stringResource(Res.string.brightness),
    palette = stringResource(Res.string.color_palette),
    preview = stringResource(Res.string.selected_color_preview),
    historyTitle = stringResource(Res.string.recent_colors),
    emptyHistory = stringResource(Res.string.no_recent_colors),
    presetsTitle = stringResource(Res.string.quick_selection),
    readRetry = stringResource(Res.string.colors_read_retry),
    saveError = stringResource(Res.string.save_error),
    cancel = stringResource(Res.string.cancel),
    confirm = stringResource(Res.string.select),
    close = if (appearance == ColorDialogAppearance.Android) stringResource(Res.string.close_color_selection) else null,
    loading = if (appearance == ColorDialogAppearance.Ios) stringResource(Res.string.colors_loading) else null,
)
