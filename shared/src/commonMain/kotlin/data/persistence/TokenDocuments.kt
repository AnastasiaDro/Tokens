package data.persistence

import kotlinx.serialization.Serializable
import kotlinx.serialization.Required
import domain.models.randomTokenId
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.MAX_TOKEN_COUNT

const val FORMAT_VERSION = 1
const val MIN_TOKENS = MIN_TOKEN_COUNT
const val MAX_TOKENS = MAX_TOKEN_COUNT
const val DEFAULT_TOKENS = 5
const val NO_MARKS = 0
const val INITIAL_REVISION = 0L
const val REVISION_STEP = 1L
const val DEFAULT_COLOR = -12517557

@Serializable
data class StoredToken(@Required val id: String = randomTokenId(), @Required val checked: Boolean = false)

@Serializable
data class TokensDocument(
    @Required val version: Int = FORMAT_VERSION,
    @Required val migrated: Boolean = false,
    @Required val tokens: List<StoredToken> = List(DEFAULT_TOKENS) { StoredToken() },
    @Required val color: Int = DEFAULT_COLOR,
    @Required val revision: Long = INITIAL_REVISION,
    // Optional for compatibility with existing version-1 documents.
    val recentColors: List<Int> = emptyList(),
)

@Serializable
data class EffectsDocument(
    @Required val version: Int = FORMAT_VERSION,
    @Required val migrated: Boolean = false,
    @Required val sound: Boolean = true,
    @Required val animation: Boolean = true,
    val keepBoardScreenOn: Boolean = false,
)
