package fr.notai.caffeine

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DurationsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `minutes left rounds up and never shows zero`() {
        assertEquals(5, minutesLeft(5 * MINUTE_MS))
        assertEquals(5, minutesLeft(4 * MINUTE_MS + 1))
        assertEquals(4, minutesLeft(4 * MINUTE_MS))
        assertEquals(1, minutesLeft(1))
        assertEquals(1, minutesLeft(-50))
    }

    @Test
    fun `next refresh lands where the shown minute changes`() {
        for (left in listOf(5 * MINUTE_MS, 4 * MINUTE_MS + 1, 90_000L)) {
            val wait = msUntilNextMinute(left)
            assertEquals(minutesLeft(left), minutesLeft(left - wait + 1))
            assertEquals(minutesLeft(left) - 1, ((left - wait) / MINUTE_MS).toInt())
        }
    }

    @Test
    fun `durations read naturally`() {
        assertEquals("5 min", context.durationText(5))
        assertEquals("1 h", context.durationText(60))
        assertEquals("1 h 5 min", context.durationText(65))
        assertEquals("12 min left", context.timeLeftText(12 * MINUTE_MS))
    }
}
