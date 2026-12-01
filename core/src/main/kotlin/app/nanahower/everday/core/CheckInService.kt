package app.nanahower.everday.core

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 打卡写入（需求 §4.1）与打卡记录值查询（需求 §5.2）。
 *
 * 规则：
 * - 每个用户每个归属日期最多一条记录，重复打卡幂等；
 * - 归属日期由 [DayWindow] 依据当时的时区与重置偏移计算；
 * - 时刻截断到秒，与数据包格式的精度一致。
 */
class CheckInService(private val store: RecordStore) {

    fun checkIn(
        user: String,
        now: Instant,
        tzOffsetMinutes: Int,
        resetOffsetMinutes: Int,
    ): CheckInResult {
        val date = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val existing = store.find(user, date)
        if (existing != null) {
            return CheckInResult(record = existing, alreadyChecked = true)
        }

        val record = Record(
            user = user,
            date = date,
            checkedAt = now.truncatedTo(ChronoUnit.SECONDS),
            tzOffsetMinutes = tzOffsetMinutes,
            resetOffsetMinutes = resetOffsetMinutes,
        )
        store.upsert(record)
        return CheckInResult(record = record, alreadyChecked = false)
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

data class CheckInResult(val record: Record, val alreadyChecked: Boolean)
