package app.nanahower.everday.data

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/**
 * 本机设置：设备标识、重置偏移（含待生效值）、主题、对方设备标识、导入导出时间。
 *
 * 只用 SharedPreferences（数据就几个键），不引入额外的持久化框架。
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 本机设备标识，首次使用时生成并永久保存（规范 §5）。 */
    val deviceId: String
        get() {
            prefs.getString(KEY_DEVICE_ID, null)?.let { return it }
            val generated = UUID.randomUUID().toString().replace("-", "").take(12)
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            return generated
        }

    var peerDeviceId: String?
        get() = prefs.getString(KEY_PEER_DEVICE_ID, null)
        set(value) = prefs.edit().putString(KEY_PEER_DEVICE_ID, value).apply()

    /** 当前生效的自定义重置偏移，单位分钟，范围 [0, 1439]（需求 §5.3）。 */
    var resetOffsetMinutes: Int
        get() = prefs.getInt(KEY_RESET_OFFSET, 0).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_RESET_OFFSET, value.coerceIn(0, 1439)).apply()

    /** 已排定、尚未生效的重置偏移。 */
    var pendingResetOffsetMinutes: Int?
        get() = prefs.getInt(KEY_PENDING_RESET_OFFSET, -1).takeIf { it >= 0 }
        set(value) = prefs.edit().putInt(KEY_PENDING_RESET_OFFSET, value ?: -1).apply()

    /** 待生效偏移的生效时刻（epoch millis）。 */
    var pendingResetOffsetEffectiveFromMillis: Long?
        get() = prefs.getLong(KEY_PENDING_RESET_FROM, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_PENDING_RESET_FROM, value ?: 0L).apply()

    var themeIndex: Int
        get() = prefs.getInt(KEY_THEME_INDEX, 0)
        set(value) = prefs.edit().putInt(KEY_THEME_INDEX, value).apply()

    var lastExportAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_EXPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_EXPORT, value ?: 0L).apply()

    /** 上次成功导入的数据包生成时间，用于提示“导入了更旧的包”。 */
    var lastImportGeneratedAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_IMPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_IMPORT, value ?: 0L).apply()

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    /** 提醒间隔，小时。 */
    var reminderIntervalHours: Int
        get() = prefs.getInt(KEY_REMINDER_INTERVAL, 3).coerceIn(1, 12)
        set(value) = prefs.edit().putInt(KEY_REMINDER_INTERVAL, value.coerceIn(1, 12)).apply()

    /** 静默时段起点（当天分钟数），默认 23:00。 */
    var quietStartMinutes: Int
        get() = prefs.getInt(KEY_QUIET_START, 23 * 60).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_QUIET_START, value.coerceIn(0, 1439)).apply()

    /** 静默时段终点（当天分钟数），默认 08:00。起点等于终点表示关闭静默。 */
    var quietEndMinutes: Int
        get() = prefs.getInt(KEY_QUIET_END, 8 * 60).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_QUIET_END, value.coerceIn(0, 1439)).apply()

    /** 已排期的下一次提醒时刻，用于冷启动自愈。 */
    var nextReminderAtMillis: Long?
        get() = prefs.getLong(KEY_NEXT_REMINDER, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_NEXT_REMINDER, value ?: 0L).apply()

    /**
     * 按当前时刻解析应当使用的重置偏移。
     *
     * 待生效的偏移一旦到达生效时刻就晋升为当前值（需求 §5.3：下一个窗口生效）。
     */
    fun effectiveResetOffsetMinutes(nowMillis: Long): Int {
        val pending = pendingResetOffsetMinutes ?: return resetOffsetMinutes
        val from = pendingResetOffsetEffectiveFromMillis ?: return resetOffsetMinutes
        if (nowMillis < from) return resetOffsetMinutes

        resetOffsetMinutes = pending
        pendingResetOffsetMinutes = null
        pendingResetOffsetEffectiveFromMillis = null
        return pending
    }

    private companion object {
        const val PREFS_NAME = "ever-day-settings"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_PEER_DEVICE_ID = "peer_device_id"
        const val KEY_RESET_OFFSET = "reset_offset_minutes"
        const val KEY_PENDING_RESET_OFFSET = "pending_reset_offset_minutes"
        const val KEY_PENDING_RESET_FROM = "pending_reset_offset_from"
        const val KEY_THEME_INDEX = "theme_index"
        const val KEY_LAST_EXPORT = "last_export_at"
        const val KEY_LAST_IMPORT = "last_import_at"
        const val KEY_REMINDER_ENABLED = "reminder_enabled"
        const val KEY_REMINDER_INTERVAL = "reminder_interval_hours"
        const val KEY_QUIET_START = "quiet_start_minutes"
        const val KEY_QUIET_END = "quiet_end_minutes"
        const val KEY_NEXT_REMINDER = "next_reminder_at"
    }
}
