package presentation.settings_screen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.Spanned
import android.text.style.URLSpan
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.cerebus.tokens.feature.tokens_feature.R
import navigation.SettingsLink

@Composable
internal fun androidSettingsLinks(): (SettingsLink) -> Unit {
    val context = LocalContext.current
    return { link ->
        context.openSettingsLink(when (link) {
            SettingsLink.Youtube -> R.string.youtube_link
            SettingsLink.OtherApps -> R.string.other_apps
        })
    }
}

internal fun Context.openSettingsLink(@StringRes resource: Int) {
    val text = resources.getText(resource) as? Spanned ?: return
    val url = text.getSpans(TEXT_START, text.length, URLSpan::class.java).firstOrNull()?.url ?: return
    try { startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
    catch (_: ActivityNotFoundException) { Toast.makeText(this, R.string.link_open_error, Toast.LENGTH_LONG).show() }
}
private const val TEXT_START = 0
