package presentation.settings_screen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.cerebus.tokens.feature.tokens_feature.R
import navigation.SettingsLink

@Composable
internal fun androidSettingsLinks(): (SettingsLink) -> Unit {
    val context = LocalContext.current
    return { link -> context.openSettingsLink(link) }
}

private fun Context.openSettingsLink(link: SettingsLink) {
    try { startActivity(Intent(Intent.ACTION_VIEW, link.url.toUri())) }
    catch (_: ActivityNotFoundException) { Toast.makeText(this, R.string.link_open_error, Toast.LENGTH_LONG).show() }
}
