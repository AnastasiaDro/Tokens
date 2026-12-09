package com.cerebus.tokens.kmp.spike

import kotlin.test.Test
import kotlin.test.assertEquals

class SpikeTest {
    @Test
    fun commonCodeIsAvailable() {
        assertEquals("Tokens KMP", spikeMessage())
    }
}
