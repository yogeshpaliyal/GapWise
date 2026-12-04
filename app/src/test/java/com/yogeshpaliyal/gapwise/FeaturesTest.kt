package com.yogeshpaliyal.gapwise

import com.yogeshpaliyal.gapwise.data.EventEntity
import com.yogeshpaliyal.gapwise.data.EventWithLogs
import com.yogeshpaliyal.gapwise.data.LogEntity
import com.yogeshpaliyal.gapwise.data.VALUE_AMOUNT
import com.yogeshpaliyal.gapwise.data.VALUE_READING
import com.yogeshpaliyal.gapwise.domain.DAY_MS
import com.yogeshpaliyal.gapwise.domain.Milestones
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import com.yogeshpaliyal.gapwise.nfc.NfcTags
import com.yogeshpaliyal.gapwise.ui.common.parseNumber
import com.yogeshpaliyal.gapwise.ui.detail.valueStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class FeaturesTest {
    private val now = System.currentTimeMillis()
    private fun item(event: EventEntity, vararg logs: LogEntity) = EventWithLogs(event, logs.toList())
    private fun ev(vararg pairs: Pair<Long, Double?>) = pairs.mapIndexed { i, (daysAgo, v) ->
        LogEntity(id = i + 1L, eventId = 1, startAt = now - daysAgo * DAY_MS, value = v)
    }.toTypedArray()

    @Test
    fun setIntervalWorksFromTheFirstLog() {
        val e = EventEntity(id = 1, name = "Oil", emoji = "🛢️", color = 0, category = "Vehicle", targetDays = 90)
        val r = RhythmCalculator.compute(item(e, *ev(10L to null)))
        assertTrue(r.fixed)
        assertEquals(90.0, r.usualDays!!, 0.0)
        assertNull(r.learnedDays)
        assertTrue(r.nextExpectedAt!! in (now + 79 * DAY_MS)..(now + 81 * DAY_MS))
    }

    @Test
    fun learnedRhythmStillNeedsThreeLogsWithoutASetInterval() {
        val e = EventEntity(id = 1, name = "Haircut", emoji = "💇", color = 0, category = "Self-care")
        assertNull(RhythmCalculator.compute(item(e, *ev(10L to null))).usualDays)
    }

    @Test
    fun countdowns() {
        val c = Milestones.countdown(LocalDate.parse("2027-06-10"), LocalDate.parse("2026-12-03"))
        assertEquals(189L, c.daysLeft)
        assertEquals(6, c.months)
        assertEquals(7, c.days)

        val future = EventEntity(id = 1, name = "Trip", emoji = "✈️", color = 0, category = "Other", isMilestone = true)
        assertTrue(item(future, LogEntity(eventId = 1, startAt = now + 3 * DAY_MS)).isCountdown(now))
        assertFalse(item(future, LogEntity(eventId = 1, startAt = now - 3 * DAY_MS)).isCountdown(now))
        assertFalse("on the day it's here", item(future, LogEntity(eventId = 1, startAt = now)).isCountdown(now))
    }

    @Test
    fun countdownsWithATime() {
        val at = now + 5 * 3_600_000L + 30 * 60_000L
        val c = com.yogeshpaliyal.gapwise.domain.TimeText.countdown(at, now)
        assertTrue(c.hasTime)
        assertEquals(0L, c.daysLeft)
        assertEquals(5, c.hours)
        assertEquals(30, c.minutes)
        assertEquals("5" to "hours to go", com.yogeshpaliyal.gapwise.domain.TimeText.countdownLeft(c))

        // Midnight is "just the date".
        val tomorrow = com.yogeshpaliyal.gapwise.domain.TimeText.startOfDay(now + DAY_MS)
        val d = com.yogeshpaliyal.gapwise.domain.TimeText.countdown(tomorrow, now)
        assertFalse(d.hasTime)
        assertEquals("Tomorrow", com.yogeshpaliyal.gapwise.domain.TimeText.countdownLine(d, now))
    }

    @Test
    fun calendarDayKeepsTheTimeButNeverGoesPastNow() {
        val tt = com.yogeshpaliyal.gapwise.domain.TimeText
        val day = tt.localDate(now).minusDays(5)
        val at = tt.atDayKeepingTime(day, now)
        assertEquals(day, tt.localDate(at))
        assertTrue(at <= now)
        assertTrue(tt.atDayKeepingTime(tt.localDate(now), now + 3_600_000L) <= System.currentTimeMillis())
    }

    @Test
    fun numbersParse() {
        assertEquals(1200.0, parseNumber("1,200")!!, 0.0)
        assertEquals(120000.0, parseNumber("1,20,000")!!, 0.0)
        assertEquals(12.5, parseNumber("12,5")!!, 0.0)
        assertEquals(1234.5, parseNumber("1,234.5")!!, 0.0)
        assertEquals(72.5, parseNumber(" 72.5 ")!!, 0.0)
        assertNull(parseNumber(""))
        assertNull(parseNumber("abc"))
    }

    @Test
    fun amountStats() {
        val e = EventEntity(id = 1, name = "Haircut", emoji = "💇", color = 0, category = "Self-care", valueMode = VALUE_AMOUNT, valueUnit = "₹")
        val s = valueStats(item(e, *ev(400L to 300.0, 200L to 400.0, 20L to 500.0, 5L to null)), now)!!
        assertEquals(900.0, s.lastYear, 0.0)
        assertEquals(1200.0, s.total, 0.0)
        assertEquals(400.0, s.average!!, 0.0)
        assertEquals(3, s.count)
    }

    @Test
    fun readingStats() {
        val e = EventEntity(id = 1, name = "Oil", emoji = "🛢️", color = 0, category = "Vehicle", valueMode = VALUE_READING, valueUnit = "km")
        val s = valueStats(item(e, *ev(300L to 10_000.0, 150L to 15_000.0, 0L to 20_400.0)), now)!!
        assertEquals(20_400.0, s.last!!, 0.0)
        assertEquals(5_200.0, s.perGap!!, 0.0)
        assertTrue(s.perMonth!! in 1_000.0..1_100.0)
    }

    @Test
    fun nfcLinks() {
        assertEquals(42L, NfcTags.eventId(NfcTags.uri(42)))
        assertNull(NfcTags.eventId(android.net.Uri.parse("https://example.com/log/42")))
        assertNull(NfcTags.eventId(android.net.Uri.parse("gapwise://log/abc")))
    }
}
