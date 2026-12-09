package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CheckInWindowTest {

    private val tz = 480 // 东八区

    private fun at(text: String): Instant = Instant.parse(text)

    @Test
    fun `default window is midnight to midnight`() {
        val date = LocalDate.of(2026, 12, 10)

        assertEquals(at("2026-12-09T16:00:00Z"), CheckInWindow.startOf(date, tz, 0))
        assertEquals(at("2026-12-10T16:00:00Z"), CheckInWindow.endOf(date, tz, 0))
    }

    @Test
    fun `the documented example is a 36 hour window`() {
        val date = LocalDate.of(2026, 12, 10)

        // 开始 8 小时、结束 20 小时 → 12-10 08:00 到 12-11 20:00
        assertEquals(at("2026-12-10T00:00:00Z"), CheckInWindow.startOf(date, tz, 8))
        assertEquals(at("2026-12-11T12:00:00Z"), CheckInWindow.endOf(date, tz, 20))
    }

    @Test
    fun `windows of consecutive days overlap`() {
        val tenth = LocalDate.of(2026, 12, 10)
        val eleventh = LocalDate.of(2026, 12, 11)
        // 东八区 12-11 12:00
        val noon = at("2026-12-11T04:00:00Z")

        assertTrue(CheckInWindow.isOpen(tenth, noon, tz, 8, 20))
        assertTrue(CheckInWindow.isOpen(eleventh, noon, tz, 8, 20))
    }

    @Test
    fun `before the start delay the window is not started`() {
        val date = LocalDate.of(2026, 12, 10)
        // 东八区 12-10 07:00
        val morning = at("2026-12-09T23:00:00Z")

        assertEquals(WindowState.NotStarted, CheckInWindow.stateOf(date, morning, tz, 8, 20))
        assertFalse(CheckInWindow.isOpen(date, morning, tz, 8, 20))
    }

    @Test
    fun `after the end delay the window is closed`() {
        val date = LocalDate.of(2026, 12, 10)
        // 东八区 12-11 21:00
        val evening = at("2026-12-11T13:00:00Z")

        assertEquals(WindowState.Closed, CheckInWindow.stateOf(date, evening, tz, 8, 20))
        assertFalse(CheckInWindow.isOpen(date, evening, tz, 8, 20))
    }

    @Test
    fun `open state is reported inside the window`() {
        val date = LocalDate.of(2026, 12, 10)
        val inside = at("2026-12-10T04:00:00Z") // 东八区 12-10 12:00

        assertEquals(WindowState.Open, CheckInWindow.stateOf(date, inside, tz, 8, 20))
    }

    @Test
    fun `a 48 hour window keeps yesterday open but not the day before`() {
        val today = LocalDate.of(2026, 12, 12)
        // 东八区 12-12 00:30，开始 0、结束 24：11 日的窗口还开着，10 日的已在 12-12 00:00 关闭
        val lateNight = at("2026-12-11T16:30:00Z")

        val open = CheckInWindow.openPastDates(
            user = "me",
            now = lateNight,
            tzOffsetMinutes = tz,
            startDelayHours = 0,
            endDelayHours = 24,
            today = today,
            isChecked = { false },
        )

        assertTrue(open.contains(LocalDate.of(2026, 12, 11)))
        assertFalse(open.contains(LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `checked days are excluded from the candidates`() {
        val today = LocalDate.of(2026, 12, 12)
        val now = at("2026-12-12T04:00:00Z") // 东八区 12-12 12:00
        val checked = setOf(LocalDate.of(2026, 12, 11))

        val open = CheckInWindow.openPastDates(
            user = "me",
            now = now,
            tzOffsetMinutes = tz,
            startDelayHours = 0,
            endDelayHours = 24,
            today = today,
            isChecked = { it in checked },
        )

        assertFalse(open.contains(LocalDate.of(2026, 12, 11)))
        assertTrue(open.isEmpty())
    }

    @Test
    fun `final day window can end exactly 24 hours after midnight`() {
        val date = LocalDate.of(2026, 12, 10)

        // 结束延迟 24 小时 = 12-12 00:00（东八区）
        assertEquals(at("2026-12-11T16:00:00Z"), CheckInWindow.endOf(date, tz, 24))
    }
}
