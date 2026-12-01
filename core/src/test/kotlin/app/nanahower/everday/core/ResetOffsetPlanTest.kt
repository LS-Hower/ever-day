package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ResetOffsetPlanTest {

    @Test
    fun `without offset the next window starts at local midnight`() {
        // 东八区 2026-12-10 23:00
        val now = Instant.parse("2026-12-10T15:00:00Z")

        val from = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes = 480, resetOffsetMinutes = 0)

        // 东八区 2026-12-11 00:00 = 2026-12-10T16:00Z
        assertEquals(Instant.parse("2026-12-10T16:00:00Z"), from)
    }

    @Test
    fun `with offset the next window starts at that hour`() {
        val now = Instant.parse("2026-12-10T15:00:00Z") // 东八区 12-10 23:00，仍在 12-10 窗口内

        val from = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes = 480, resetOffsetMinutes = 480)

        // 12-10 的窗口是 12-10 08:00 – 12-11 08:00，所以结束于东八区 12-11 08:00
        assertEquals(Instant.parse("2026-12-11T00:00:00Z"), from)
    }

    @Test
    fun `early morning belongs to the previous window`() {
        val now = Instant.parse("2026-12-09T19:00:00Z") // 东八区 12-10 03:00，属于 12-09

        val from = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes = 480, resetOffsetMinutes = 480)

        // 12-09 的窗口结束于 12-10 08:00（东八区）= 12-10T00:00Z
        assertEquals(Instant.parse("2026-12-10T00:00:00Z"), from)
    }

    @Test
    fun `next window start is always after now`() {
        val now = Instant.parse("2026-12-10T00:00:00Z")

        val from = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes = 480, resetOffsetMinutes = 0)

        assertEquals(true, from.isAfter(now))
    }
}
