package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 打卡写入（需求 §4.1、§4.6 补签）与打卡记录值查询（需求 §5.2）。
 *
 * 规则：
 * - 每个用户每个归属日期最多一条记录；
 * - 归属日期由 [DayWindow] 依据当时的时区与重置偏移计算；
 * - 补签：归属日期 d 的窗口结束后再延长 24 小时，因此第 n 天的打卡可以拖到第 n+1 天补齐；
 * - 不能为未来日期打卡；
 * - 时刻截断到秒，与数据包格式的精度一致。
 */
class CheckInService(private val store: RecordStore) {

    fun checkIn(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        resetOffsetMinutes: Int,
        targetDate: LocalDate? = null,
    ): CheckInOutcome {
        val currentDate = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val date = targetDate ?: currentDate

        if (date.isAfter(currentDate)) return CheckInOutcome.Closed
        if (!DayWindow.isOpen(date, now, tzOffsetMinutes, resetOffsetMinutes)) return CheckInOutcome.Closed

        val existing = store.find(user, date)
        if (existing != null) {
            return CheckInOutcome.AlreadyChecked(existing, backfilled = date != currentDate)
        }

        val record = Record(
            user = user,
            date = date,
            checkedAt = now.truncatedTo(ChronoUnit.SECONDS),
            tzOffsetMinutes = tzOffsetMinutes,
            resetOffsetMinutes = resetOffsetMinutes,
        )
        store.upsert(record)
        return CheckInOutcome.Recorded(record, backfilled = date != currentDate)
    }

    /**
     * 可以补签的那一天；没有可补签的日期时返回 null。
     *
     * 只往前看一天：补签窗口本身就是正常窗口再延长 24 小时。
     */
    fun backfillCandidate(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        resetOffsetMinutes: Int,
    ): LocalDate? {
        val current = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val previous = current.minusDays(1)

        if (store.find(user, previous) != null) return null
        return previous.takeIf { DayWindow.isOpen(it, now, tzOffsetMinutes, resetOffsetMinutes) }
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

    /** 当天已有记录。 */
    data class AlreadyChecked(val record: Record, val backfilled: Boolean) : CheckInOutcome

    /** 窗口已关闭，或目标日期在未来。 */
    data object Closed : CheckInOutcome
}
