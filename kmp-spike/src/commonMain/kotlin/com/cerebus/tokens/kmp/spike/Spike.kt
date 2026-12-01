package com.cerebus.tokens.kmp.spike

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

fun spikeMessage(): String = "Tokens KMP"

@Composable
fun TokensSharedApp(content: @Composable () -> Unit = { Text(spikeMessage()) }) {
    MaterialTheme { content() }
}
