package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReminderScheduleTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val quietNight = QuietHours(23 * 60, 8 * 60)

    private fun at(text: String): Instant = Instant.parse(text)

    @Test
    fun `first reminder fires at the window start`() {
        val windowStart = at("2026-12-10T16:00:00Z") // 东八区 12-11 00:00
        val now = at("2026-12-10T15:30:00Z")

        val next = ReminderSchedule.nextSlotAfter(now, windowStart, 3, QuietHours.disabled, zone)

        assertEquals(windowStart, next)
    }

    @Test
    fun `after the window start it steps by the interval`() {
        val windowStart = at("2026-12-10T16:00:00Z") // 东八区 00:00
        val now = at("2026-12-10T16:05:00Z") // 00:05

        val next = ReminderSchedule.nextSlotAfter(now, windowStart, 3, QuietHours.disabled, zone)

        assertEquals(at("2026-12-10T19:00:00Z"), next) // 东八区 03:00
    }

    @Test
    fun `skips slots that are already past without catching up`() {
        val windowStart = at("2026-12-10T16:00:00Z") // 东八区 00:00
        val now = at("2026-12-11T01:00:00Z") // 东八区 09:00，已经错过 03:00 与 06:00

        val next = ReminderSchedule.nextSlotAfter(now, windowStart, 3, QuietHours.disabled, zone)

        assertEquals(at("2026-12-11T04:00:00Z"), next) // 东八区 12:00
    }

    @Test
    fun `quiet hours defer a reminder to their end`() {
        val windowStart = at("2026-12-10T16:00:00Z") // 东八区 00:00，落在 23:00–08:00 静默里
        val now = at("2026-12-10T15:30:00Z")

        val next = ReminderSchedule.nextSlotAfter(now, windowStart, 3, quietNight, zone)

        assertEquals(at("2026-12-11T00:00:00Z"), next) // 东八区 08:00
    }

    @Test
    fun `quiet hours wrap around midnight`() {
        assertEquals(true, quietNight.contains(23 * 60))
        assertEquals(true, quietNight.contains(2 * 60))
        assertEquals(true, quietNight.contains(7 * 60 + 59))
        assertEquals(false, quietNight.contains(8 * 60))
        assertEquals(false, quietNight.contains(12 * 60))
    }

    @Test
    fun `quiet hours can be a daytime window`() {
        val daytime = QuietHours(12 * 60, 14 * 60)

        assertEquals(true, daytime.contains(13 * 60))
        assertEquals(false, daytime.contains(11 * 60))
        assertEquals(false, daytime.contains(14 * 60))
    }

    @Test
    fun `disabled quiet hours never match`() {
        assertEquals(false, QuietHours.disabled.enabled)
        assertEquals(false, QuietHours.disabled.contains(3 * 60))
        assertEquals(false, QuietHours(0, 0).contains(0))
    }

    @Test
    fun `deferring in the evening jumps to tomorrow morning`() {
        val at2300 = at("2026-12-10T15:00:00Z") // 东八区 23:00 整

        val deferred = ReminderSchedule.deferPastQuiet(at2300, quietNight, zone)

        assertEquals(at("2026-12-11T00:00:00Z"), deferred) // 东八区次日 08:00
    }

    @Test
    fun `deferring in the small hours jumps to the same morning`() {
        val at0300 = at("2026-12-10T19:00:00Z") // 东八区 03:00

        val deferred = ReminderSchedule.deferPastQuiet(at0300, quietNight, zone)

        assertEquals(at("2026-12-11T00:00:00Z"), deferred) // 仍然当天 08:00
    }

    @Test
    fun `window start helper matches the attribution window`() {
        val instant = at("2026-12-10T19:00:00Z") // 东八区 12-11 03:00，重置 8 小时时属于 12-10

        val start = DayWindow.windowStart(instant, tzOffsetMinutes = 480, resetOffsetMinutes = 480)

        assertEquals(at("2026-12-10T00:00:00Z"), start) // 东八区 12-10 08:00
    }
}
