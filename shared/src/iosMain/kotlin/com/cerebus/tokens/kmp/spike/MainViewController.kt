package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.window.ComposeUIViewController
import data.persistence.IosRepositories
import data.persistence.iosStorageDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

fun mainViewController() = IosApp.createViewController()

/** Owns one set of file-backed repositories for the lifetime of the iOS application. */
internal object IosApp {
    val repositories = IosRepositories(
        iosStorageDirectory(),
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )

    fun createViewController() = ComposeUIViewController { TokensSharedApp() }
}
