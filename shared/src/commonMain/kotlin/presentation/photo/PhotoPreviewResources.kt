package presentation.photo

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.photo_loading
import tokens.shared.generated.resources.photo_unavailable

data class PhotoPreviewText(val loading: String, val unavailable: String)

@Composable
fun photoPreviewText(): PhotoPreviewText = PhotoPreviewText(
    loading = stringResource(Res.string.photo_loading),
    unavailable = stringResource(Res.string.photo_unavailable),
)
