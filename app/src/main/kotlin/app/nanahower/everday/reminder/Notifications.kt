package app.nanahower.everday.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.nanahower.everday.MainActivity
import app.nanahower.everday.R

/**
 * 打卡提醒的通知。
 *
 * 用普通通知渠道（IMPORTANCE_DEFAULT），不指定铃声、不做全屏弹出——
 * 有没有声音、要不要震动完全交给用户自己的通知设置。
 */
object Notifications {

    const val CHANNEL_ID = "checkin_reminder"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "打卡提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "提醒你今天还没有打卡"
        }
        manager.createNotificationChannel(channel)
    }

    fun showReminder(context: Context, text: String) {
        ensureChannel(context)

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.brand_green))
            .setContentTitle("今天还没打卡")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        // 没有通知权限时这里会抛 SecurityException，直接忽略：
        // 设置页会提示用户去开启。
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
