package data.persistence

internal const val LEGACY_MAX_TOKENS = 10
internal const val UNSET_COLOR = 0

internal fun migrateTokens(current: TokensDocument, legacy: Map<String, *>): TokensDocument {
    val size = (legacy["TokensNumber"] as? Int ?: DEFAULT_TOKENS).coerceIn(MIN_TOKENS, LEGACY_MAX_TOKENS)
    val positions = (legacy["CheckedTokenIndices"] as? Set<*>)?.mapNotNull { (it as? String)?.toIntOrNull() }?.toSet()
        ?: List((legacy["CheckedTokensNumber"] as? Int ?: NO_MARKS).coerceIn(NO_MARKS, size)) { it }.toSet()
    val color = (legacy["CheckedTokensColor"] as? Int ?: DEFAULT_COLOR).let {
        if (it == UNSET_COLOR) DEFAULT_COLOR else it
    }
    return current.copy(migrated = true, tokens = List(size) { StoredToken(checked = it in positions) }, color = color)
}

internal fun migrateEffects(current: EffectsDocument, legacy: Map<String, *>): EffectsDocument =
    current.copy(migrated = true, sound = legacy["SoundPlaying"] as? Boolean ?: true,
        animation = legacy["AnimationShowing"] as? Boolean ?: true)
