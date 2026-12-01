package app.nanahower.everday.core

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * 静默时段：这段时间内不发提醒。起止可以跨午夜（如 23:00–08:00）。
 *
 * 起止相同表示静默关闭。
 */
data class QuietHours(val startMinute: Int, val endMinute: Int) {

    val enabled: Boolean get() = startMinute != endMinute

    fun contains(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        return if (startMinute < endMinute) {
            minuteOfDay >= startMinute && minuteOfDay < endMinute
        } else {
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }

    companion object {
        fun of(start: LocalTime, end: LocalTime): QuietHours =
            QuietHours(start.hour * 60 + start.minute, end.hour * 60 + end.minute)

        val disabled = QuietHours(0, 0)
    }
}

/**
 * 打卡提醒的排期（需求之外的新增功能，规则全部在这里，方便纯 JVM 测试）。
 *
 * 规则：
 * - 从“窗口起点”开始，每隔 [intervalHours] 小时提醒一次，直到当天打卡；
 * - 落在静默时段内的提醒推迟到静默结束；
 * - 错过多个时段（例如设备关机）时，只取当前时刻之后的第一个时段，不补发。
 */
object ReminderSchedule {

    fun isQuiet(at: Instant, quiet: QuietHours, zone: ZoneId): Boolean {
        if (!quiet.enabled) return false
        val local = at.atZone(zone).toLocalTime()
        return quiet.contains(local.hour * 60 + local.minute)
    }

    /** 严格晚于 [now] 的第一个提醒时刻。 */
    fun nextSlotAfter(
        now: Instant,
        windowStart: Instant,
        intervalHours: Int,
        quiet: QuietHours,
        zone: ZoneId,
    ): Instant {
        require(intervalHours >= 1) { "intervalHours must be at least 1" }

        val slot = if (now.isBefore(windowStart)) {
            windowStart
        } else {
            val elapsedHours = Duration.between(windowStart, now).toHours()
            val steps = elapsedHours / intervalHours + 1
            windowStart.plus(Duration.ofHours(steps * intervalHours.toLong()))
        }

        return deferPastQuiet(slot, quiet, zone)
    }

    /** 如果 [at] 落在静默时段，返回静默结束时的那一刹那；否则原样返回。 */
    fun deferPastQuiet(at: Instant, quiet: QuietHours, zone: ZoneId): Instant {
        if (!isQuiet(at, quiet, zone)) return at

        val local = at.atZone(zone)
        var candidate = local.toLocalDate().atStartOfDay().plusMinutes(quiet.endMinute.toLong())
        if (!candidate.isAfter(local.toLocalDateTime())) {
            candidate = candidate.plusDays(1)
        }
        return candidate.atZone(zone).toInstant()
    }
}
