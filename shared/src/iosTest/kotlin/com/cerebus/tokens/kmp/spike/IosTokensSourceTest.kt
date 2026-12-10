package com.cerebus.tokens.kmp.spike

import data.persistence.IosRepositories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.tokens_screen.TokensCommand
import presentation.tokens_screen.TokensController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosTokensSourceTest {
    @Test fun clickThroughControllerSurvivesReopening() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-controller-test-" + NSUUID().UUIDString).toPath()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val scope = CoroutineScope(firstJob + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = IosTokensSource(repositories, scope)
            val controller = TokensController(
                repositories.tokens, source.state, source.state.value,
                { source.state.value }, source::retry, {}, scope,
            )
            val observed = withTimeoutOrNull(TEST_TIMEOUT_MS) { source.state.first { it.ready } }
            assertTrue(observed?.ready == true, "Source state: ${source.state.value}")
            val loaded = withTimeoutOrNull(TEST_TIMEOUT_MS) { controller.state.first { !it.loading && it.board != null } }
            assertTrue(loaded != null, "Controller state: ${controller.state.value}")
            val id = requireNotNull(loaded.board).tokens.first().id
            controller.onStart()
            controller.onAction(TokensCommand.TokenClicked(id))
            val saved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                controller.state.first { it.board?.tokens?.first()?.checked == true && !it.saving }
            }
            assertTrue(saved != null, "Controller did not publish the saved click")
            assertFalse(requireNotNull(saved).writeFailure)
            repositories.reinforcement.setEnabled(true)
            val photoEnabled = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                source.state.first { it.snapshot?.reinforcement?.enabled == true }
            }
            assertTrue(photoEnabled != null, "Source did not observe the photo setting")
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            assertEquals(saved.board?.revision, reopened.tokens.board.first().revision)
            assertTrue(reopened.tokens.board.first().tokens.first().isChecked)
            assertEquals(id, reopened.tokens.board.first().tokens.first().id)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
    }
}
