package data.persistence

import androidx.datastore.core.CorruptionException
import domain.repository.MAX_TOKEN_COUNT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

class IosRepositoriesTest {
    @Test fun reinforcementSettingsSurviveReopening() = runBlocking {
        val directory = temporaryDirectory()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val first = IosRepositories(directory, CoroutineScope(firstJob + Dispatchers.Default))
            first.reinforcement.setPhotoUri((first.reinforcement.photoDirectory() / PHOTO_NAME).toString())
            first.reinforcement.setEnabled(true)
            val saved = first.reinforcement.settings.first()
            assertTrue(saved.enabled)
            assertTrue(saved.photoUri?.endsWith(PHOTO_NAME) == true)
            first.reinforcement.setEnabled(false)
            firstJob.cancelAndJoin()

            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            val restored = reopened.reinforcement.settings.first()
            assertFalse(restored.enabled)
            assertEquals(saved.photoUri, restored.photoUri)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun foreignPhotoPathDoesNotReplaceSavedPhoto() = runBlocking {
        val directory = temporaryDirectory()
        val job = SupervisorJob()
        try {
            val repository = IosRepositories(directory, CoroutineScope(job + Dispatchers.Default)).reinforcement
            val savedPath = (repository.photoDirectory() / PHOTO_NAME).toString()
            repository.setPhotoUri(savedPath)
            try {
                repository.setPhotoUri((directory / FOREIGN_PHOTO_DIRECTORY / PHOTO_NAME).toString())
                fail("Foreign photo path must be rejected")
            } catch (_: IllegalArgumentException) { }
            assertEquals(savedPath, repository.settings.first().photoUri)
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun existingReinforcementDocumentRestoresSavedPhoto() = runBlocking {
        val directory = temporaryDirectory()
        val job = SupervisorJob()
        try {
            FileSystem.SYSTEM.createDirectories(directory)
            FileSystem.SYSTEM.write(directory / REINFORCEMENT_FILE_NAME) { writeUtf8(EXISTING_REINFORCEMENT_DOCUMENT) }
            val repository = IosRepositories(directory, CoroutineScope(job + Dispatchers.Default)).reinforcement
            val restored = repository.settings.first()
            assertTrue(restored.enabled)
            assertEquals((repository.photoDirectory() / PHOTO_NAME).toString(), restored.photoUri)
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun progressAndIndependentEffectsSurviveReopening() = runBlocking {
        val directory = temporaryDirectory()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val first = IosRepositories(directory, CoroutineScope(firstJob + Dispatchers.Default))
            first.tokens.resize(MAX_TOKEN_COUNT)
            val id = first.tokens.board.first().tokens.last().id
            coroutineScope {
                launch { repeat(EVEN_CLICKS) { first.tokens.toggle(id) } }
                launch { first.tokens.setColor(COLOR) }
                launch { first.effects.setAnimation(false) }
                launch { first.effects.setSound(false) }
            }
            assertFalse(first.tokens.board.first().tokens.last().isChecked)
            first.tokens.setChecked(id, true)
            val savedBoard = first.tokens.board.first()
            val savedColors = first.tokens.colorSettings.first()
            val savedEffects = first.effects.settings.first()
            firstJob.cancelAndJoin()
            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            assertEquals(savedBoard, reopened.tokens.board.first())
            assertEquals(savedColors, reopened.tokens.colorSettings.first())
            assertEquals(savedEffects, reopened.effects.settings.first())
            assertFalse(savedEffects.sound)
            assertFalse(savedEffects.animation)
            assertEquals(COLOR, savedBoard.color)
            assertTrue(savedBoard.tokens.last().isChecked)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun failedAtomicWriteKeepsSavedBoardAndRetryPersists() = runBlocking {
        val directory = temporaryDirectory()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val fileSystem = FailingWritesFileSystem()
        try {
            val first = IosRepositories(directory, CoroutineScope(firstJob + Dispatchers.Default), fileSystem)
            first.tokens.resize(SINGLE_TOKEN)
            val saved = first.tokens.board.first()
            val path = directory / TOKENS_FILE_NAME
            val savedContent = FileSystem.SYSTEM.read(path) { readUtf8() }
            val id = saved.tokens.single().id
            fileSystem.failWrites = true
            try { first.tokens.toggle(id); fail("Write must fail") } catch (_: IOException) { }
            assertEquals(saved, first.tokens.board.first())
            assertEquals(savedContent, FileSystem.SYSTEM.read(path) { readUtf8() })
            fileSystem.failWrites = false
            assertTrue(first.tokens.toggle(id).completedByUser)
            val committed = first.tokens.board.first()
            firstJob.cancelAndJoin()
            val reopened = IosRepositories(directory, CoroutineScope(secondJob + Dispatchers.Default))
            assertEquals(committed, reopened.tokens.board.first())
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun corruptFileIsNotReplacedWithDefaults() = runBlocking {
        val directory = temporaryDirectory()
        val job = SupervisorJob()
        try {
            FileSystem.SYSTEM.createDirectories(directory)
            val path = directory / TOKENS_FILE_NAME
            FileSystem.SYSTEM.write(path) { writeUtf8(CORRUPT_JSON) }
            val repositories = IosRepositories(directory, CoroutineScope(job + Dispatchers.Default))
            try { repositories.tokens.board.first(); fail("Read must fail") } catch (_: CorruptionException) { }
            assertEquals(CORRUPT_JSON, FileSystem.SYSTEM.read(path) { readUtf8() })
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun applicationSupportPathIsStable() {
        assertEquals(iosStorageDirectory(), iosStorageDirectory())
        assertTrue(iosStorageDirectory().toString().contains("Application Support"))
    }

    private fun temporaryDirectory(): Path =
        (NSTemporaryDirectory() + "tokens-repositories-test-" + NSUUID().UUIDString).toPath()

    private class FailingWritesFileSystem : ForwardingFileSystem(FileSystem.SYSTEM) {
        var failWrites = false
        override fun atomicMove(source: Path, target: Path) {
            if (failWrites) throw IOException("Expected atomic write failure")
            super.atomicMove(source, target)
        }
    }

    private companion object {
        const val EVEN_CLICKS = 10
        const val COLOR = -65536
        const val SINGLE_TOKEN = 1
        const val CORRUPT_JSON = "{broken"
        const val PHOTO_NAME = "selected-photo.jpg"
        const val FOREIGN_PHOTO_DIRECTORY = "Elsewhere"
        const val EXISTING_REINFORCEMENT_DOCUMENT =
            """{"version":1,"migrated":true,"enabled":true,"photoUri":"$PHOTO_NAME"}"""
    }
}
