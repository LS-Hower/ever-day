package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 打卡写入（需求 §4.1、§4.2）与打卡记录值查询（需求 §5.3）。
 *
 * 规则：
 * - 每个归属日期最多一条记录；
 * - 只有落在 [CheckInWindow] 里的日期才能打卡；窗口可以重叠，所以同一天可能既能打今天、也能补昨天；
 * - 不能给窗口还没开始的未来日期打卡；
 * - 时刻截断到秒，与数据包格式的精度一致。
 */
class CheckInService(private val store: RecordStore) {

    fun checkIn(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        startDelayHours: Int,
        endDelayHours: Int,
        targetDate: LocalDate,
    ): CheckInOutcome {
        if (!CheckInWindow.isOpen(targetDate, now, tzOffsetMinutes, startDelayHours, endDelayHours)) {
            return CheckInOutcome.Closed
        }

        val existing = store.find(user, targetDate)
        if (existing != null) {
            return CheckInOutcome.AlreadyChecked(existing, backfilled = isBackfilled(existing, tzOffsetMinutes))
        }

        val record = Record(
            user = user,
            date = targetDate,
            checkedAt = now.truncatedTo(ChronoUnit.SECONDS),
            tzOffsetMinutes = tzOffsetMinutes,
            // 数据包 v1 里的字段就是“窗口起点相对当地 00:00 的偏移”，以分钟表示
            resetOffsetMinutes = startDelayHours * 60,
        )
        store.upsert(record)
        return CheckInOutcome.Recorded(record, backfilled = isBackfilled(record, tzOffsetMinutes))
    }

    /** 现状：可以补签的日期，从近到远。 */
    fun backfillCandidates(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        startDelayHours: Int,
        endDelayHours: Int,
        today: LocalDate,
    ): List<LocalDate> = CheckInWindow.openPastDates(
        user = user,
        now = now,
        tzOffsetMinutes = tzOffsetMinutes,
        startDelayHours = startDelayHours,
        endDelayHours = endDelayHours,
        today = today,
        isChecked = { store.find(user, it) != null },
    )

    /** 这条记录是不是“事后补的”：打卡时刻所在的日历日期晚于它的归属日期。 */
    fun isBackfilled(record: Record, tzOffsetMinutes: Int = record.tzOffsetMinutes): Boolean {
        val localDate = record.checkedAt
            .atOffset(java.time.ZoneOffset.ofTotalSeconds(tzOffsetMinutes * 60))
            .toLocalDate()
        return localDate.isAfter(record.date)
    }

    fun recordOf(user: String, date: LocalDate): Record? = store.find(user, date)

    /** 某一天结算时的打卡记录值。 */
    fun recordValueAt(user: String, day: LocalDate): Int =
        StreakV1.valueAt(datesOf(user), day)

    /** 累计打卡天数（去重后的归属日期数）。 */
    fun totalCheckedDays(user: String): Int = datesOf(user).toSet().size

    private fun datesOf(user: String): List<LocalDate> =
        store.all().filter { it.user == user }.map { it.date }
}

sealed interface CheckInOutcome {
    /** 新写入了一条记录。 */
    data class Recorded(val record: Record, val backfilled: Boolean) : CheckInOutcome

    /** 该日期已有记录。 */
    data class AlreadyChecked(val record: Record, val backfilled: Boolean) : CheckInOutcome

    /** 窗口未开放或已关闭。 */
    data object Closed : CheckInOutcome
}
