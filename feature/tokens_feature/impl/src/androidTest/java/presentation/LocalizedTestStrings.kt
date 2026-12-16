package presentation

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal fun StringResource.localized(): String = runBlocking { getString(this@localized) }
