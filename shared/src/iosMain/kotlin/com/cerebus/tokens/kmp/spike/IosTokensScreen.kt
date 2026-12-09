package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import presentation.state.StorageFailure
import presentation.tokens_screen.SharedTokenBoard
import presentation.tokens_screen.TokensCommand
import presentation.tokens_screen.TokensController

@Composable
internal fun IosTokensScreen(
    controller: TokensController,
    tokens: TokenBoardRepository,
    scope: CoroutineScope,
    countDialog: MutableState<Int?>,
) {
    val state by controller.state.collectAsState()
    val board = state.board
    val ready = !state.loading && board != null && state.error != StorageFailure.READ
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(SCREEN_PADDING)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CONTROL_GAP)) {
            OutlinedButton(onClick = { controller.onAction(TokensCommand.SelectCountClicked) }, enabled = ready) {
                Text("Количество: ${board?.count ?: MIN_TOKEN_COUNT}")
            }
            OutlinedButton(onClick = { controller.onAction(TokensCommand.ClearClicked) }, enabled = ready) {
                Text("Очистить")
            }
        }
        if (state.loading || state.error != null) {
            TextButton(onClick = { controller.onAction(TokensCommand.RetryClicked) },
                enabled = state.error != null && !state.saving) {
                Text(when (state.error) {
                    StorageFailure.READ -> "Не удалось прочитать жетоны. Повторить"
                    StorageFailure.WRITE -> "Не удалось сохранить. Повторить"
                    null -> "Загрузка жетонов"
                })
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(BOARD_WEIGHT)) {
            val wideLayout = maxWidth >= WIDE_WINDOW_MIN_WIDTH && maxHeight >= WIDE_WINDOW_MIN_HEIGHT
            SharedTokenBoard(
                tokens = board?.tokens.orEmpty(),
                enabled = ready,
                onTokenClick = { controller.onAction(TokensCommand.TokenClicked(it)) },
                onClear = { controller.onAction(TokensCommand.ClearClicked) },
                baseColor = Color(BASE_COLOR_ARGB.toInt()),
                preferredDiameter = TOKEN_DIAMETER,
                preferredGap = TOKEN_GAP,
                minimumTouchTarget = MINIMUM_TOUCH_TARGET,
                description = "Жетон",
                checkedDescription = "Отмечен",
                uncheckedDescription = "Не отмечен",
                modifier = Modifier.fillMaxSize(),
                wideLayout = wideLayout,
            )
        }
    }
    countDialog.value?.let { initialCount ->
        CountDialog(initialCount, tokens, scope) { countDialog.value = null }
    }
}

@Composable
private fun CountDialog(
    initialCount: Int,
    tokens: TokenBoardRepository,
    scope: CoroutineScope,
    dismiss: () -> Unit,
) {
    var draft by remember(initialCount) { mutableIntStateOf(initialCount) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        title = { Text("Количество жетонов") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CONTROL_GAP)) {
                    OutlinedButton(onClick = { draft-- }, enabled = !saving && draft > MIN_TOKEN_COUNT) {
                        Text("−")
                    }
                    Text(draft.toString(), style = MaterialTheme.typography.headlineMedium)
                    OutlinedButton(onClick = { draft++ }, enabled = !saving && draft < MAX_TOKEN_COUNT) {
                        Text("+")
                    }
                }
                if (failed) Text("Не удалось сохранить. Попробуйте ещё раз")
            }
        },
        confirmButton = {
            Button(onClick = {
                saving = true
                failed = false
                scope.launch {
                    try {
                        tokens.resize(draft)
                        dismiss()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        saving = false
                    }
                }
            }, enabled = !saving && draft != initialCount) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !saving) { Text("Отмена") }
        },
    )
}

private val SCREEN_PADDING = 16.dp
private val CONTROL_GAP = 8.dp
private val TOKEN_DIAMETER = 68.dp
private val TOKEN_GAP = 8.dp
private val MINIMUM_TOUCH_TARGET = 48.dp
private val WIDE_WINDOW_MIN_WIDTH = 600.dp
private val WIDE_WINDOW_MIN_HEIGHT = 400.dp
private const val BASE_COLOR_ARGB = 0xFF808080
private const val BOARD_WEIGHT = 1f
