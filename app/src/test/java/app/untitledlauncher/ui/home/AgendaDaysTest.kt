package app.untitledlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/** What the calendar card holds: the next event, then the next three days that have something. */
class AgendaDaysTest {
    private fun at(day: Int, hour: Int): Long = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, 0) }.timeInMillis
    private fun ev(id: Long, day: Int, hour: Int, allDay: Boolean = false) =
        StackCard.Event(id, "e$id", at(day, hour), at(day, hour + 1), allDay = allDay)

    @Test
    fun emptyDaysAreSkipped() {
        // The evening of the 18th: something on the 19th, nothing on the 20th and 21st, then the
        // 22nd and 23rd. Only the 19th was shown (the window was three days of the calendar).
        val now = at(18, 22)
        val all = listOf(ev(1, 19, 6), ev(2, 22, 6), ev(3, 22, 14), ev(4, 23, 15), ev(5, 24, 6))
        val c = nextAndLater(all, now)!!
        assertEquals(1L, c.id)
        assertEquals(listOf(2L, 3L, 4L), c.later.map { it.id })
    }

    @Test
    fun anAllDayEventCanLead() {
        val now = at(18, 22)
        val c = nextAndLater(listOf(ev(1, 20, 0, allDay = true), ev(2, 20, 9)), now)!!
        assertEquals(1L, c.id)
        assertEquals(listOf(2L), c.later.map { it.id })
    }

    @Test
    fun nothingWithinTheWeekNoCard() {
        assertNull(nextAndLater(listOf(ev(1, 28, 6)), at(18, 22)))
    }
}
