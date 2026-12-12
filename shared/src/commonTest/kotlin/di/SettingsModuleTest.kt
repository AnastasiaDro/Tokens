package di

import org.koin.dsl.koinApplication
import presentation.settings_screen.SettingsNavigator
import presentation.settings_screen.SettingsNavigator.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class SettingsModuleTest {
    @Test
    fun createsIndependentNavigatorsWithoutReplayingDestinations() {
        val application = koinApplication { modules(settingsModule()) }
        try {
            val first = application.koin.get<SettingsNavigator>()
            val second = application.koin.get<SettingsNavigator>()
            assertNotSame(first, second)

            val firstDestinations = mutableListOf<Destination>()
            val secondDestinations = mutableListOf<Destination>()
            val expectedFirst = listOf<Destination>(Destination.SelectCount(TEST_COUNT))
            val expectedSecond = listOf<Destination>(Destination.SelectColor)
            second.bind { secondDestinations += it }.use {
                first.bind { firstDestinations += it }.use {
                    first.selectCount(TEST_COUNT)
                    second.selectColor()
                }
                assertEquals(expectedFirst, firstDestinations)
                assertEquals(expectedSecond, secondDestinations)

                first.youtube()
                val reboundDestinations = mutableListOf<Destination>()
                first.bind { reboundDestinations += it }.use {
                    assertTrue(reboundDestinations.isEmpty())
                    first.back()
                    assertEquals(listOf<Destination>(Destination.Back), reboundDestinations)
                }
                assertEquals(expectedFirst, firstDestinations)
                assertEquals(expectedSecond, secondDestinations)
            }
        } finally {
            application.close()
        }
    }

    private companion object {
        const val TEST_COUNT = 5
    }
}
