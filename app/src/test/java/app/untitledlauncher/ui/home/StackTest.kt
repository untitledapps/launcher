package app.untitledlauncher.ui.home

import app.untitledlauncher.weather.Forecast
import app.untitledlauncher.weather.Sky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pill's stack: which cards, in what order, which one comes forward, and where the pages fall. */
class StackTest {
    private val now = 1_000_000_000L
    private val forecast = Forecast(now, 0.0, 0.0, 10.0, Sky.Cloudy, true, emptyList(), emptyList())
    private val charging = BatteryNow(44, charging = true, fullInMs = 0)
    private val low = BatteryNow(12, charging = false, fullInMs = 0)

    /** Turned on from the clock or the settings, the weather never came to the pill. */
    @Test
    fun turningTheWeatherOnBringsItToThePillAndTheClock() {
        val s = app.untitledlauncher.data.LauncherSettings()
        assertEquals(listOf(false, true, true), listOf(s.weather, s.stackWeather, s.clockWeather))
    }

    @Test
    fun cardsKeepTheirOrder() {
        val event = StackCard.Event(1, "Work", now + 3_600_000, now + 7_200_000)
        val cards = stackCards(music = true, torchOn = true, alarm = now + 60_000, event = event, power = charging, weather = forecast)
        assertEquals(listOf("music", "torch", "alarm${now + 60_000}", event.key, "battery", "weather"), cards.map { it.key })
        assertEquals(emptyList<StackCard>(), stackCards(false, false, null, null, null, null))
    }

    @Test
    fun batteryOnlyWhenItHasSomethingToSay() {
        assertTrue(charging.worthACard())
        assertTrue(low.worthACard())
        assertTrue(BatteryNow(15, false, 0).worthACard())
        assertFalse(BatteryNow(16, false, 0).worthACard())
        // Full, plugged in: nothing to say.
        assertFalse(BatteryNow(100, true, 0).worthACard())
    }

    @Test
    fun mostPressingComesForward() {
        val alarm = StackCard.Alarm(now + 30 * 60_000)
        val event = StackCard.Event(1, "Work", now + 10 * 60_000, now + 3_600_000)
        val cards = listOf(StackCard.Music, alarm, event, StackCard.Battery(low), StackCard.Torch)
        assertEquals(4, urgentIndex(cards, now)) // torch 90
        assertEquals(3, urgentIndex(cards.dropLast(1), now)) // low battery 80
        assertEquals(2, urgentIndex(cards.take(3), now)) // event 60, before the alarm's 50
        assertEquals(1, urgentIndex(cards.take(2), now))
        assertEquals(-1, urgentIndex(listOf(StackCard.Music, StackCard.Battery(charging), StackCard.Weather(forecast)), now))
        // An alarm further than an hour away, an event long started: not pressing.
        assertEquals(-1, urgentIndex(listOf(StackCard.Alarm(now + 2 * 3_600_000), StackCard.Event(2, "", now - 20 * 60_000, now + 60_000)), now))
    }

    @Test
    fun aCardArrivingDoesNotMoveTheOneShown() {
        // Weather on show, page 5000; the battery card comes in before it (charging starts).
        val before = listOf("music", "alarm", "event", "weather")
        val page = 5000
        val o1 = stackOffset(before, null, 0, page).let { stackOffset(before, "weather", 0, page) }
        assertEquals(3, cardAt(page, o1, before.size))
        val after = listOf("music", "alarm", "event", "battery", "weather")
        val o2 = stackOffset(after, "weather", 3, page)
        // Same page, same card: nothing flashes.
        assertEquals("weather", after[cardAt(page, o2, after.size)])
    }

    @Test
    fun aCardLeavingLeavesTheNextInItsPlace() {
        val before = listOf("music", "torch", "alarm", "weather")
        val page = 4997
        val o1 = stackOffset(before, "torch", 0, page)
        assertEquals("torch", before[cardAt(page, o1, before.size)])
        // Torch off while shown: the card now at its place (the alarm), not whichever one.
        val after = listOf("music", "alarm", "weather")
        val o2 = stackOffset(after, "torch", 1, page)
        assertEquals("alarm", after[cardAt(page, o2, after.size)])
        // Last card gone: the one before it.
        val o3 = stackOffset(listOf("music", "alarm"), "weather", 3, page)
        assertEquals(1, cardAt(page, o3, 2))
    }

    @Test
    fun pagesLoopBothWays() {
        for (n in 1..6) for (page in listOf(0, 1, 4999, 5000, 9999)) for (offset in 0 until n) {
            val c = cardAt(page, offset, n)
            assertTrue(c in 0 until n)
            assertEquals(c, cardAt(page + n, offset, n))
            assertEquals(Math.floorMod(c + 1, n), cardAt(page + 1, offset, n))
        }
        assertEquals(0, cardAt(123, 4, 0))
    }

    @Test
    fun nearestPageIsTheShortWay() {
        val n = 5
        for (page in 4995..5005) for (offset in 0 until n) for (index in 0 until n) {
            val to = nearestPage(page, index, offset, n)
            assertEquals(index, cardAt(to, offset, n))
            assertTrue("$page→$to", kotlin.math.abs(to - page) <= n / 2)
        }
    }

    @Test
    fun whereTheStackGoesByItself() {
        // Open: it's being read, nothing moves.
        assertEquals(2, stackTarget(open = true, swiped = false, urgent = 4, stay = 2))
        // Left alone: the most pressing, else the first (the song).
        assertEquals(4, stackTarget(open = false, swiped = false, urgent = 4, stay = 2))
        assertEquals(0, stackTarget(open = false, swiped = false, urgent = -1, stay = 2))
        // Swiped by hand: where it was put.
        assertEquals(2, stackTarget(open = false, swiped = true, urgent = 4, stay = 2))
    }

    @Test
    fun minutesRoundUp() {
        assertEquals(1, minutesLeft(0))
        assertEquals(1, minutesLeft(1))
        assertEquals(1, minutesLeft(60_000))
        assertEquals(2, minutesLeft(60_001))
        assertEquals(90, minutesLeft(90 * 60_000L))
    }
}
