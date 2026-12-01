package app.nanahower.everday.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.nanahower.everday.core.DayWindow
import app.nanahower.everday.core.QuietHours
import app.nanahower.everday.core.RecordStore
import app.nanahower.everday.core.ReminderSchedule
import app.nanahower.everday.core.ResetOffsetPlan
import app.nanahower.everday.data.SettingsStore
import java.time.Instant
import java.time.ZoneId

/**
 * 打卡提醒的排期与闹钟注册。
 *
 * 用一次性闹钟而不是重复闹钟：Doze 下重复闹钟会被合并、漂移，
 * 而每次触发后重排可以顺便重新判断“今天是否已打卡”“是否已经跨天”。
 *
 * 所有方法会读数据库，调用方必须确保不在主线程。
 */
class ReminderScheduler(
    private val context: Context,
    private val settings: SettingsStore,
    private val records: RecordStore,
) {

    fun ensureScheduled() {
        if (!settings.reminderEnabled) {
            cancel()
            return
        }

        val target = nextReminderAt() ?: run {
            cancel()
            return
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent()
        val atMillis = target.toEpochMilli()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // 没有精确闹钟权限时退化为省电模式下的近似闹钟：可能晚几分钟到一小时。
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pendingIntent)
        }

        settings.nextReminderAtMillis = atMillis
    }

    fun cancel() {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager?.cancel(pendingIntent())
        settings.nextReminderAtMillis = null
        Notifications.cancel(context)
    }

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
    }

    /** 下一次提醒时刻；已打卡则排到下一个窗口起点。 */
    fun nextReminderAt(now: Instant = Instant.now()): Instant? {
        val zone = ZoneId.systemDefault()
        val tzOffsetMinutes = now.atZone(zone).offset.totalSeconds / 60
        val resetOffsetMinutes = settings.effectiveResetOffsetMinutes(now.toEpochMilli())
        val quiet = QuietHours(settings.quietStartMinutes, settings.quietEndMinutes)

        val date = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val alreadyChecked = records.find(settings.deviceId, date) != null

        return if (alreadyChecked) {
            ReminderSchedule.deferPastQuiet(
                ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes, resetOffsetMinutes),
                quiet,
                zone,
            )
        } else {
            ReminderSchedule.nextSlotAfter(
                now = now,
                windowStart = DayWindow.windowStart(now, tzOffsetMinutes, resetOffsetMinutes),
                intervalHours = settings.reminderIntervalHours,
                quiet = quiet,
                zone = zone,
            )
        }
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val REQUEST_CODE = 2001
    }
}
