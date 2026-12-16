package presentation.tokens_screen

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

fun Modifier.observeBoardInteraction(onAction: ((TokensAction) -> Unit)?): Modifier {
    if (onAction == null) return this
    return pointerInput(onAction) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.pressed || it.previousPressed }) {
                    onAction(TokensAction.UserInteraction)
                }
            }
        }
    }
}
