package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 归属日期计算（需求 §3、§5.3）。
 *
 * 归属日期 d 的窗口是 `[d 00:00 + offset, d+1 00:00 + offset)`，
 * 因此把本地时间整体减去 offset 后取日历日期即可。
 */
object DayWindow {

    fun attributionDate(instant: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): LocalDate {
        val local = instant.atOffset(ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60))
        return local.toLocalDateTime()
            .minusMinutes(resetOffsetMinutes.toLong())
            .toLocalDate()
    }

    /** [instant] 所在窗口的开始时刻（归属日期的 00:00 + offset）。 */
    fun windowStart(instant: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Instant {
        val zone = ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60)
        val date = attributionDate(instant, tzOffsetMinutes, resetOffsetMinutes)
        return date.atStartOfDay().plusMinutes(resetOffsetMinutes.toLong()).toInstant(zone)
    }
}
