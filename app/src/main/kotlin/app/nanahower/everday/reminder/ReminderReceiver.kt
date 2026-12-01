package app.nanahower.everday.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.nanahower.everday.EverDayApp
import app.nanahower.everday.core.DayWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * 提醒到点时执行：真的查一次数据库再决定要不要通知。
 *
 * 必须重新判断，因为闹钟排下之后用户可能已经打卡、或者跨天了。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? EverDayApp ?: return
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val settings = container.settings

                if (settings.reminderEnabled) {
                    val now = Instant.now()
                    val zone = ZoneId.systemDefault()
                    val tzOffsetMinutes = now.atZone(zone).offset.totalSeconds / 60
                    val resetOffsetMinutes = settings.effectiveResetOffsetMinutes(now.toEpochMilli())
                    val date = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
                    val checked = container.recordStore.find(settings.deviceId, date) != null

                    if (checked) {
                        Notifications.cancel(context)
                    } else {
                        Notifications.showReminder(
                            context,
                            "${date.monthValue} 月 ${date.dayOfMonth} 日还没打卡，点一下就好。",
                        )
                    }
                }
            } finally {
                runCatching { app.container.reminderScheduler.ensureScheduled() }
                pending.finish()
            }
        }
    }
}
