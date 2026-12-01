package app.nanahower.everday.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.nanahower.everday.EverDayApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 重启、改时间、改时区、应用更新后重新对齐闹钟。
 *
 * 不做这件事的话，用户重启一次手机，提醒就永久不响了。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? EverDayApp ?: return
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.reminderScheduler.ensureScheduled()
            } finally {
                pending.finish()
            }
        }
    }
}
