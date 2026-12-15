package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import presentation.isTabletBoardWindow
import presentation.tokens_screen.overlapsTopEndControl
import presentation.tokens_screen.planIosBoard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IosBoardContentGeometryTest {
    @Test
    fun photoKeepsEveryTokenVisibleWithoutShrinkingIt() {
        for ((width, height) in WINDOWS) {
            for (count in MIN_COUNT..MAX_COUNT) {
                val withoutPhoto = plan(width, height, count, showPhoto = false)
                val withPhoto = plan(width, height, count)
                assertTrue(withPhoto.tokens.diameter > NO_SIZE)
                assertEquals(withoutPhoto.tokens.diameter, withPhoto.tokens.diameter)
                assertTrue(withPhoto.tokens.rowWidth(withPhoto.tokens.columns) <= withPhoto.boardWidth)
                assertTrue(withPhoto.tokens.height <= withPhoto.boardHeight)
                assertTrue(withPhoto.boardLeft + withPhoto.boardWidth <= width)
                assertTrue(withPhoto.boardTop + withPhoto.boardHeight <= height)
                if (withPhoto.photoSize == NO_SIZE) continue
                assertTrue(withPhoto.photoSize >= MINIMUM_DIAMETER)
                val photoTop = withPhoto.photoTop ?: if (withPhoto.photoBelow) height - withPhoto.photoSize
                    else (height - withPhoto.photoSize) / CENTER_DIVISOR
                assertTrue(photoTop >= NO_SIZE && photoTop + withPhoto.photoSize <= height)
                when {
                    withPhoto.photoBelow -> assertTrue(photoTop >= withPhoto.boardHeight)
                    withPhoto.photoLeft != null -> {
                        assertTrue(assertNotNull(withPhoto.photoLeft) >= withPhoto.boardLeft + withPhoto.boardWidth)
                        assertTrue(assertNotNull(withPhoto.photoLeft) + withPhoto.photoSize <= width)
                    }
                    withPhoto.photoTop != null -> {
                        val tokensTop = withPhoto.boardTop +
                            (withPhoto.boardHeight - withPhoto.tokens.height) / CENTER_DIVISOR
                        assertTrue(photoTop + withPhoto.photoSize <= tokensTop)
                    }
                    else -> assertTrue(withPhoto.boardWidth + withPhoto.photoSize <= width)
                }
            }
        }
    }

    @Test
    fun twentyTokensUsePhoneAndTabletGrids() {
        val phone = plan(PHONE_WIDTH, PHONE_HEIGHT, MAX_COUNT)
        val tablet = plan(AIR_WIDTH, AIR_HEIGHT, MAX_COUNT)
        val portrait = plan(AIR_HEIGHT, AIR_WIDTH, MAX_COUNT)
        val narrowPortrait = plan(NARROW_WIDTH, AIR_WIDTH, MAX_COUNT)
        assertEquals(GRID_COLUMNS, phone.tokens.columns)
        assertEquals(GRID_COLUMNS, tablet.tokens.columns)
        assertEquals(GRID_COLUMNS, portrait.tokens.columns)
        assertEquals(GRID_COLUMNS, narrowPortrait.tokens.columns)
        assertEquals(ROWS_AT_MAX_COUNT, tablet.tokens.rows)
        assertEquals(ROWS_AT_MAX_COUNT, portrait.tokens.rows)
        assertEquals(PREFERRED_DIAMETER, phone.tokens.diameter)
        assertEquals(TABLET_DIAMETER, tablet.tokens.diameter)
        assertEquals(TABLET_DIAMETER, portrait.tokens.diameter)
        assertEquals(PREFERRED_GAP, phone.tokens.gap)
        assertEquals(TABLET_TOKEN_GAP, tablet.tokens.gap)
        assertEquals(TABLET_TOKEN_GAP, tablet.tokens.horizontalGap)
        assertEquals(TABLET_TOKEN_GAP, portrait.tokens.gap)
        assertEquals(PORTRAIT_HORIZONTAL_GAP, portrait.tokens.horizontalGap)
        assertEquals(NO_SIZE, tablet.boardTop)
        assertEquals(PORTRAIT_SHIFT * CENTER_DIVISOR, plan(AIR_HEIGHT, AIR_WIDTH, MAX_COUNT, showPhoto = false).boardTop)
        assertTrue(phone.photoSize >= MINIMUM_DIAMETER)
        assertTrue(tablet.photoSize >= MINIMUM_DIAMETER)
        assertTrue(portrait.photoSize in PORTRAIT_PHOTO_RANGE)
        assertFalse(portrait.photoBelow)
        val portraitGridTop = portrait.boardTop + (portrait.boardHeight - portrait.tokens.height) / CENTER_DIVISOR
        assertEquals(PHOTO_GAP, portraitGridTop - assertNotNull(portrait.photoTop) - portrait.photoSize)
        assertTrue(narrowPortrait.photoBelow)
        assertNull(narrowPortrait.photoTop)
    }

    @Test
    fun portraitAirAddsRowsBelowTheSamePhotoAndFirstRow() {
        val first = plan(AIR_HEIGHT, AIR_WIDTH, MIN_COUNT)
        val firstTop = assertNotNull(first.photoTop)
        assertEquals(AIR_HEIGHT / CENTER_DIVISOR, first.photoSize)
        for (count in MIN_COUNT..MAX_COUNT) {
            val layout = plan(AIR_HEIGHT, AIR_WIDTH, count)
            assertEquals(firstTop, layout.photoTop)
            assertEquals(first.photoSize, layout.photoSize)
            val gridTop = layout.boardTop + (layout.boardHeight - layout.tokens.height) / CENTER_DIVISOR
            assertEquals(firstTop + first.photoSize + PHOTO_GAP, gridTop)
            assertTrue(gridTop + layout.tokens.height <= AIR_WIDTH)
        }
    }

    @Test
    fun portraitUsesBothMarginsBeforeReducingPhoto() {
        val fullSize = AIR_HEIGHT / CENTER_DIVISOR
        val gridHeight = ROWS_AT_MAX_COUNT * (TABLET_DIAMETER + TABLET_TOKEN_GAP) - TABLET_TOKEN_GAP
        val exactHeight = fullSize + PHOTO_GAP + gridHeight
        val exact = plan(AIR_HEIGHT, exactHeight, MAX_COUNT)
        assertEquals(fullSize, exact.photoSize)
        assertEquals(NO_SIZE, exact.photoTop)
        val tight = plan(AIR_HEIGHT, exactHeight - PHOTO_GAP, MAX_COUNT)
        assertEquals(fullSize - PHOTO_GAP, tight.photoSize)
        assertEquals(NO_SIZE, tight.photoTop)
        assertEquals(TABLET_DIAMETER, tight.tokens.diameter)
        assertEquals(gridHeight, tight.boardHeight)
    }

    @Test
    fun landscapeCentersTheGroupAndFitsTheTargetPhotoWhenSpaceAllows() {
        val air = plan(AIR_WIDTH, AIR_HEIGHT, MAX_COUNT)
        val roomy = plan(ROOMY_WIDTH, ROOMY_HEIGHT, MAX_COUNT)
        val one = plan(AIR_WIDTH, AIR_HEIGHT, MIN_COUNT)
        assertEquals(LANDSCAPE_PHOTO_LIMIT, air.photoSize)
        assertEquals(LANDSCAPE_PHOTO_LIMIT, roomy.photoSize)
        assertEquals(LANDSCAPE_PHOTO_LIMIT, one.photoSize)

        for ((width, height, geometry) in listOf(
            Triple(AIR_WIDTH, AIR_HEIGHT, air), Triple(ROOMY_WIDTH, ROOMY_HEIGHT, roomy),
            Triple(AIR_WIDTH, AIR_HEIGHT, one),
        )) {
            val left = assertNotNull(geometry.photoLeft)
            val top = assertNotNull(geometry.photoTop)
            val rightInset = width - left - geometry.photoSize
            assertTrue(kotlin.math.abs(geometry.boardLeft - rightInset) <= ROUNDING_TOLERANCE)
            assertTrue(rightInset >= SCREEN_PADDING)
            assertEquals(PHOTO_GAP, left - geometry.boardLeft - geometry.boardWidth)
            assertTrue(kotlin.math.abs(height - top * CENTER_DIVISOR - geometry.photoSize) <= ROUNDING_TOLERANCE)
            assertFalse(geometry.overlapsTopEndControl(width, height, MINIMUM_DIAMETER))
        }
    }

    @Test
    fun photoYieldsToTokensAndMenuInTightWindow() {
        val full = plan(TIGHT_WIDTH, TIGHT_HEIGHT, MAX_COUNT)
        assertEquals(NO_SIZE, full.photoSize)
        assertTrue(full.overlapsTopEndControl(TIGHT_WIDTH, TIGHT_HEIGHT, MINIMUM_DIAMETER))

        val reservedWidth = TIGHT_WIDTH - MINIMUM_DIAMETER - PREFERRED_GAP
        val reserved = plan(reservedWidth, TIGHT_HEIGHT, MAX_COUNT, viewportWidth = TIGHT_WIDTH)
        assertFalse(reserved.overlapsTopEndControl(TIGHT_WIDTH, TIGHT_HEIGHT, MINIMUM_DIAMETER))
        assertTrue(reserved.tokens.diameter > NO_SIZE)
    }

    private fun plan(width: Int, height: Int, count: Int, showPhoto: Boolean = true, viewportWidth: Int = width) =
        with(Density(1f)) {
            val tablet = isTabletBoardWindow((viewportWidth + SCREEN_PADDING * CENTER_DIVISOR).dp,
                (height + SCREEN_PADDING * CENTER_DIVISOR).dp)
            planIosBoard(width, height, count, PREFERRED_DIAMETER.dp, showPhoto, tablet, viewportWidth)
        }

    private companion object {
        const val MIN_COUNT = 1
        const val MAX_COUNT = 20
        const val NO_SIZE = 0
        const val GRID_COLUMNS = 5
        const val ROWS_AT_MAX_COUNT = 4
        const val TABLET_DIAMETER = 96
        const val TABLET_TOKEN_GAP = 14
        const val PORTRAIT_HORIZONTAL_GAP = 40
        const val PORTRAIT_SHIFT = 28
        const val PREFERRED_DIAMETER = 68
        const val PREFERRED_GAP = 8
        const val MINIMUM_DIAMETER = 48
        const val SCREEN_PADDING = 16
        const val CENTER_DIVISOR = 2
        const val ROUNDING_TOLERANCE = 1
        const val PHOTO_GAP = 28
        const val PHONE_WIDTH = 635
        const val PHONE_HEIGHT = 342
        const val AIR_WIDTH = 1148
        const val AIR_HEIGHT = 756
        const val ROOMY_WIDTH = 1334
        const val ROOMY_HEIGHT = 946
        const val NARROW_WIDTH = 520
        const val TIGHT_WIDTH = 320
        const val TIGHT_HEIGHT = 300
        const val LANDSCAPE_PHOTO_LIMIT = 450
        val PORTRAIT_PHOTO_RANGE = 300..400
        val WINDOWS = listOf(
            PHONE_WIDTH to PHONE_HEIGHT, AIR_WIDTH to AIR_HEIGHT, AIR_HEIGHT to AIR_WIDTH,
            ROOMY_WIDTH to ROOMY_HEIGHT, NARROW_WIDTH to AIR_WIDTH, TIGHT_WIDTH to TIGHT_HEIGHT,
        )
    }
}
