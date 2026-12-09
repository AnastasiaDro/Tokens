package domain.models

import platform.Foundation.NSUUID

internal actual fun randomTokenId(): String = NSUUID().UUIDString
