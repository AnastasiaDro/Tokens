package com.cerebus.tokens.kmp.spike

import presentation.tokens_screen.boardContentGeometry
import presentation.tokens_screen.overlapsTopEndControl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosBoardContentGeometryTest {
    @Test
    fun photoKeepsEveryTokenVisibleWithoutShrinkingIt() {
        for ((width, height, wideLayout) in WINDOWS) {
            for (count in MIN_COUNT..MAX_COUNT) {
                val withoutPhoto = plan(width, height, count, wideLayout, showPhoto = false)
                val withPhoto = plan(width, height, count, wideLayout, showPhoto = true)
                assertTrue(withPhoto.tokens.diameter > NO_SIZE)
                assertTrue(withPhoto.tokens.diameter >= withoutPhoto.tokens.diameter)
                assertTrue(withPhoto.tokens.rowWidth(withPhoto.tokens.columns) <= withPhoto.boardWidth)
                assertTrue(withPhoto.tokens.height <= withPhoto.boardHeight)
                if (withPhoto.photoSize > NO_SIZE) {
                    assertTrue(withPhoto.photoSize >= MINIMUM_DIAMETER)
                    if (withPhoto.photoBelow) {
                        assertTrue(withPhoto.boardHeight + withPhoto.photoSize <= height)
                    } else {
                        assertTrue(withPhoto.boardWidth + withPhoto.photoSize <= width)
                    }
                }
            }
        }
    }

    @Test
    fun twentyTokensUsePhoneAndTabletGrids() {
        val phone = plan(PHONE_WIDTH, PHONE_HEIGHT, MAX_COUNT, wideLayout = false, showPhoto = true)
        val tablet = plan(TABLET_WIDTH, TABLET_HEIGHT, MAX_COUNT, wideLayout = true, showPhoto = true)
        val portrait = plan(PORTRAIT_WIDTH, PORTRAIT_HEIGHT, MAX_COUNT,
            wideLayout = true, showPhoto = true)
        assertEquals(PHONE_COLUMNS, phone.tokens.columns)
        assertEquals(TABLET_COLUMNS, tablet.tokens.columns)
        assertEquals(TABLET_COLUMNS, portrait.tokens.columns)
        assertTrue(phone.photoSize >= MINIMUM_DIAMETER)
        assertTrue(tablet.photoSize >= MINIMUM_DIAMETER)
        assertTrue(portrait.photoSize >= MINIMUM_DIAMETER)
        assertTrue(portrait.photoBelow)
    }

    @Test
    fun photoYieldsToTokensAndMenuInTightWindow() {
        val full = plan(TIGHT_WIDTH, TIGHT_HEIGHT, MAX_COUNT, wideLayout = false, showPhoto = true)
        assertEquals(NO_SIZE, full.photoSize)
        assertTrue(full.overlapsTopEndControl(TIGHT_WIDTH, TIGHT_HEIGHT, MINIMUM_DIAMETER))

        val reservedWidth = TIGHT_WIDTH - MINIMUM_DIAMETER - PREFERRED_GAP
        val reserved = plan(reservedWidth, TIGHT_HEIGHT, MAX_COUNT, wideLayout = false, showPhoto = true)
        assertFalse(reserved.overlapsTopEndControl(TIGHT_WIDTH, TIGHT_HEIGHT, MINIMUM_DIAMETER))
        assertTrue(reserved.tokens.diameter > NO_SIZE)
    }

    private fun plan(width: Int, height: Int, count: Int, wideLayout: Boolean, showPhoto: Boolean) =
        boardContentGeometry(width, height, count, PREFERRED_DIAMETER, PREFERRED_GAP,
            MINIMUM_DIAMETER, wideLayout, showPhoto, PREFERRED_PHOTO_SIZE)

    private companion object {
        const val MIN_COUNT = 1
        const val MAX_COUNT = 20
        const val NO_SIZE = 0
        const val PHONE_COLUMNS = 5
        const val TABLET_COLUMNS = 10
        const val PREFERRED_DIAMETER = 68
        const val PREFERRED_GAP = 8
        const val MINIMUM_DIAMETER = 48
        const val PREFERRED_PHOTO_SIZE = 150
        const val PHONE_WIDTH = 800
        const val PHONE_HEIGHT = 320
        const val TABLET_WIDTH = 1200
        const val TABLET_HEIGHT = 700
        const val PORTRAIT_WIDTH = 700
        const val PORTRAIT_HEIGHT = 1100
        const val TIGHT_WIDTH = 320
        const val TIGHT_HEIGHT = 300
        val WINDOWS = listOf(
            Triple(PHONE_WIDTH, PHONE_HEIGHT, false),
            Triple(TABLET_WIDTH, TABLET_HEIGHT, true),
            Triple(PORTRAIT_WIDTH, PORTRAIT_HEIGHT, true),
            Triple(TIGHT_WIDTH, TIGHT_HEIGHT, false),
        )
    }
}
