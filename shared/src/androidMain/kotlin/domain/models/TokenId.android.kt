package domain.models

internal actual fun randomTokenId(): String = java.util.UUID.randomUUID().toString()
