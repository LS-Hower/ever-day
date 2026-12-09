package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 打卡窗口（需求 §3、§5.4）。
 *
 * 归属日期 d 的窗口是：
 *
 * ```
 * [d 00:00 + startDelay, d+1 00:00 + endDelay)
 * ```
 *
 * 开始延迟把窗口起点往后推（最多 23 小时），结束延迟把终点往后推（最多 24 小时）。
 * 窗口长度在 1–48 小时之间，因此相邻几天可以重叠——同一个时刻可能既能为今天打卡，
 * 也能补上昨天。
 */
object CheckInWindow {

    const val MAX_START_DELAY_HOURS = 23
    const val MAX_END_DELAY_HOURS = 24

    /** 补签最多往前看几天：窗口最长 48 小时，三天足以覆盖所有可能。 */
    const val LOOKBACK_DAYS = 3

    fun startOf(date: LocalDate, tzOffsetMinutes: Int, startDelayHours: Int): Instant =
        date.atStartOfDay()
            .plusHours(startDelayHours.toLong())
            .toInstant(zone(tzOffsetMinutes))

    fun endOf(date: LocalDate, tzOffsetMinutes: Int, endDelayHours: Int): Instant =
        date.plusDays(1).atStartOfDay()
            .plusHours(endDelayHours.toLong())
            .toInstant(zone(tzOffsetMinutes))

    fun isOpen(
        date: LocalDate,
        now: Instant,
        tzOffsetMinutes: Int,
        startDelayHours: Int,
        endDelayHours: Int,
    ): Boolean {
        val start = startOf(date, tzOffsetMinutes, startDelayHours)
        val end = endOf(date, tzOffsetMinutes, endDelayHours)
        return !now.isBefore(start) && now.isBefore(end)
    }

    /** 今天这一天的窗口状态，供界面显示“还没开始 / 可以打卡 / 已结束”。 */
    fun stateOf(
        date: LocalDate,
        now: Instant,
        tzOffsetMinutes: Int,
        startDelayHours: Int,
        endDelayHours: Int,
    ): WindowState = when {
        now.isBefore(startOf(date, tzOffsetMinutes, startDelayHours)) -> WindowState.NotStarted
        now.isBefore(endOf(date, tzOffsetMinutes, endDelayHours)) -> WindowState.Open
        else -> WindowState.Closed
    }

    /** [day] 及之前若干天里仍然开着、且还没打卡的日期，从近到远。 */
    fun openPastDates(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        startDelayHours: Int,
        endDelayHours: Int,
        today: LocalDate,
        isChecked: (LocalDate) -> Boolean,
    ): List<LocalDate> = (1..LOOKBACK_DAYS)
        .map { today.minusDays(it.toLong()) }
        .filter { date ->
            !isChecked(date) &&
                isOpen(date, now, tzOffsetMinutes, startDelayHours, endDelayHours)
        }

    private fun zone(tzOffsetMinutes: Int): ZoneOffset =
        ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60)
}

enum class WindowState { NotStarted, Open, Closed }
