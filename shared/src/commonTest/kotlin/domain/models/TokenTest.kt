package domain.models

import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TokenTest {
    @Test
    fun defaultIdsAreDistinctAndNonempty() {
        val first = Token(isChecked = false, checkedColor = TEST_COLOR)
        val second = Token(isChecked = false, checkedColor = TEST_COLOR)
        assertTrue(first.id.isNotBlank())
        assertTrue(second.id.isNotBlank())
        assertNotEquals(first.id, second.id)
    }

    private companion object {
        const val TEST_COLOR = 0
    }
}
