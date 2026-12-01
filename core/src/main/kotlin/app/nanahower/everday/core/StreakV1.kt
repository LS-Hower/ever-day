package app.nanahower.everday.core

import java.time.LocalDate

/**
 * 断连时记录缓降 v1（需求 §5.2）。
 *
 * 连续第 n 天未打卡时减少 2^(n-1)，最低为 0；打卡则正常 +1 并把 gap 计数归零。
 */
object StreakV1 {

    const val VERSION = 1

    /** 从首条打卡日期一直算到最后一条，返回每一天结算后的打卡记录值。 */
    fun history(checkedDates: Collection<LocalDate>): Map<LocalDate, Int> {
        val last = checkedDates.maxOrNull() ?: return emptyMap()
        return historyUntil(checkedDates, last)
    }

    /** 指定某一归属日期结算时的值；该日早于首条记录时为 0。 */
    fun valueAt(checkedDates: Collection<LocalDate>, day: LocalDate): Int =
        historyUntil(checkedDates, day)[day] ?: 0

    /** 供图片/一句话以外的展示使用：总打卡天数。 */
    fun totalChecked(checkedDates: Collection<LocalDate>): Int = checkedDates.toSet().size

    private fun historyUntil(checkedDates: Collection<LocalDate>, until: LocalDate): Map<LocalDate, Int> {
        val first = checkedDates.minOrNull() ?: return emptyMap()
        if (until.isBefore(first)) return emptyMap()

        val checked = checkedDates.toHashSet()
        val result = LinkedHashMap<LocalDate, Int>()
        var value = 0L
        var missedRun = 0

        var day = first
        while (!day.isAfter(until)) {
            if (checked.contains(day)) {
                value += 1
                missedRun = 0
            } else {
                missedRun += 1
                value = maxOf(0L, value - penalty(missedRun))
            }
            result[day] = value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            day = day.plusDays(1)
        }
        return result
    }

    private fun penalty(missedRun: Int): Long =
        if (missedRun >= 31) Long.MAX_VALUE else 1L shl (missedRun - 1)
}
