package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Values match the Android Tokens theme. */
internal object SharedTokensColors {
    val Background = Color(BACKGROUND_ARGB)
    val PrimaryText = Color(PRIMARY_TEXT_ARGB)
    val SecondaryText = Color(SECONDARY_TEXT_ARGB)
    val Action = Color(ACTION_ARGB)
    val PressedAction = Color(PRESSED_ACTION_ARGB)
    val SwitchCheckedTrack = Color(SWITCH_CHECKED_TRACK_ARGB)
    val SwitchUncheckedTrack = Color(SWITCH_UNCHECKED_TRACK_ARGB)
    val SwitchThumb = Color(SWITCH_THUMB_ARGB)
    val Divider = Color(DIVIDER_ARGB)
    val MenuSurface = Color(MENU_SURFACE_ARGB)
    val MenuPressed = Color(MENU_PRESSED_ARGB)
    val WarmActionContainer = Color(WARM_ACTION_CONTAINER_ARGB)

    private const val BACKGROUND_ARGB = 0xFFFFF8F4
    private const val PRIMARY_TEXT_ARGB = 0xFF1A1A1A
    private const val SECONDARY_TEXT_ARGB = 0xFF6B7280
    private const val ACTION_ARGB = 0xFFD9480F
    private const val PRESSED_ACTION_ARGB = 0xFFB9380A
    private const val SWITCH_CHECKED_TRACK_ARGB = 0xFF22C55E
    private const val SWITCH_UNCHECKED_TRACK_ARGB = 0xFFD1D5DB
    private const val SWITCH_THUMB_ARGB = 0xFFFFFFFF
    private const val DIVIDER_ARGB = 0xFFE5E7EB
    private const val MENU_SURFACE_ARGB = 0xFFFFFFFF
    private const val MENU_PRESSED_ARGB = 0xFFFCE8DF
    private const val WARM_ACTION_CONTAINER_ARGB = 0xFFFFF1E8
}

private val SharedLightColors = lightColorScheme(
    primary = SharedTokensColors.Action,
    onPrimary = SharedTokensColors.SwitchThumb,
    primaryContainer = SharedTokensColors.Background,
    onPrimaryContainer = SharedTokensColors.PrimaryText,
    secondary = SharedTokensColors.SecondaryText,
    onSecondary = SharedTokensColors.SwitchThumb,
    secondaryContainer = SharedTokensColors.Background,
    onSecondaryContainer = SharedTokensColors.PrimaryText,
    background = SharedTokensColors.Background,
    onBackground = SharedTokensColors.PrimaryText,
    surface = SharedTokensColors.Background,
    onSurface = SharedTokensColors.PrimaryText,
    onSurfaceVariant = SharedTokensColors.SecondaryText,
    outline = SharedTokensColors.Divider,
    outlineVariant = SharedTokensColors.Divider,
)

private val SharedTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = BODY_SIZE_SP.sp,
        lineHeight = BODY_LINE_HEIGHT_SP.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = TITLE_SIZE_SP.sp,
        lineHeight = BODY_LINE_HEIGHT_SP.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = LABEL_SIZE_SP.sp,
        lineHeight = LABEL_LINE_HEIGHT_SP.sp,
    ),
)

private val SharedShapes = Shapes(medium = RoundedCornerShape(CORNER_RADIUS_DP.dp))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharedTokensTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalRippleConfiguration provides RippleConfiguration(color = SharedTokensColors.PressedAction),
    ) {
        MaterialTheme(
            colorScheme = SharedLightColors,
            typography = SharedTypography,
            shapes = SharedShapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}

private const val BODY_SIZE_SP = 16
private const val TITLE_SIZE_SP = 20
private const val LABEL_SIZE_SP = 12
private const val BODY_LINE_HEIGHT_SP = 24
private const val LABEL_LINE_HEIGHT_SP = 16
private const val CORNER_RADIUS_DP = 16
