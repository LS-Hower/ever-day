package app.nanahower.everday.core

import java.time.Instant
import java.time.ZoneOffset

/**
 * 自定义重置时间的生效点（需求 §5.3：修改在**下一个窗口**生效）。
 *
 * 如果立即生效，在窗口末尾改设置会追溯性地改变“今天”的归属日期，
 * 所以改为：新偏移从当前窗口结束的那一刻开始启用。
 */
object ResetOffsetPlan {

    /** 当前窗口的结束时刻，也就是新偏移的生效时刻。 */
    fun nextWindowStart(now: Instant, tzOffsetMinutes: Int, resetOffsetMinutes: Int): Instant {
        val zone = ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60)
        val local = now.atOffset(zone).toLocalDateTime()
        val attributedDate = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val nextStartLocal = attributedDate.plusDays(1).atStartOfDay().plusMinutes(resetOffsetMinutes.toLong())
        return nextStartLocal.toInstant(zone)
    }
}
