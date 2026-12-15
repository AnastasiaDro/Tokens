package com.cerebus.tokens.kmp.ios

import kotlinx.serialization.Serializable

@Serializable internal data object Board
@Serializable internal data object Settings
@Serializable internal data class IosCountDestination(val count: Int)
@Serializable internal data object IosColorDestination
@Serializable internal data object IosPhotoDestination
