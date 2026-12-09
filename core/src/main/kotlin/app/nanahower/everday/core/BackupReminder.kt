package app.nanahower.everday.core

import java.time.Duration
import java.time.Instant

/**
 * 备份提醒（需求 §4.3：超过 30 天未导出时给出温和提示，不强制）。
 *
 * 没有服务器，导出的数据包就是唯一的兜底，所以值得提醒；但语气要克制，
 * 不要变成每天拦着用户的弹窗。
 */
object BackupReminder {

    const val THRESHOLD_DAYS = 30

    fun message(lastExportAt: Instant?, now: Instant, hasRecords: Boolean): String? {
        if (!hasRecords) return null

        if (lastExportAt == null) {
            return "还没导出过备份，建议导出一次数据包"
        }

        val days = Duration.between(lastExportAt, now).toDays()
        if (days < THRESHOLD_DAYS) return null

        return "距上次导出已 $days 天，建议导出一次备份"
    }
}
