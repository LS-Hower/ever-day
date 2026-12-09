package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * 归属日期计算（需求 §3、§5.3）。
 *
 * 归属日期 d 的窗口是 `[d 00:00 + offset, d+1 00:00 + offset)`，
 * 因此把本地时间整体减去 offset 后取日历日期即可。
 */
object DayWindow {

    /** 补签把窗口再延长 24 小时：第 n 天的打卡截止到第 n+1 天窗口结束。 */
    const val MAKE_UP_EXTENSION_HOURS = 24L

    fun attributionDate(instant: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): LocalDate {
        val local = instant.atOffset(ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60))
        return local.toLocalDateTime()
            .minusMinutes(resetOffsetMinutes.toLong())
            .toLocalDate()
    }

    /** 某个归属日期的窗口起点。 */
    fun startOf(date: LocalDate, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Instant {
        val zone = ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60)
        return date.atStartOfDay().plusMinutes(resetOffsetMinutes.toLong()).toInstant(zone)
    }

    /** [instant] 所在窗口的开始时刻。 */
    fun windowStart(instant: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Instant =
        startOf(attributionDate(instant, tzOffsetMinutes, resetOffsetMinutes), tzOffsetMinutes, resetOffsetMinutes)

    /** 补签窗口的结束时刻：正常窗口结束时刻再往后 24 小时。 */
    fun makeUpDeadline(date: LocalDate, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Instant =
        startOf(date, tzOffsetMinutes, resetOffsetMinutes)
            .plus(24 + MAKE_UP_EXTENSION_HOURS, ChronoUnit.HOURS)

    /** [date] 此刻是否还能打卡（含补签）。 */
    fun isOpen(date: LocalDate, now: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Boolean {
        val start = startOf(date, tzOffsetMinutes, resetOffsetMinutes)
        return !now.isBefore(start) && now.isBefore(makeUpDeadline(date, tzOffsetMinutes, resetOffsetMinutes))
    }
}
