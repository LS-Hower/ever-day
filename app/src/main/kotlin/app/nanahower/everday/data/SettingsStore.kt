package app.nanahower.everday.data

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/**
 * 本机设置：设备标识、重置偏移、对方设备标识、上次同步时间。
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

    /** 自定义重置偏移，单位分钟，范围 [0, 1439]（需求 §5.3）。 */
    var resetOffsetMinutes: Int
        get() = prefs.getInt(KEY_RESET_OFFSET, 0).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_RESET_OFFSET, value.coerceIn(0, 1439)).apply()

    var lastExportAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_EXPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_EXPORT, value ?: 0L).apply()

    /** 上次成功导入的数据包生成时间，用于提示“导入了更旧的包”。 */
    var lastImportGeneratedAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_IMPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_IMPORT, value ?: 0L).apply()

    private companion object {
        const val PREFS_NAME = "ever-day-settings"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_PEER_DEVICE_ID = "peer_device_id"
        const val KEY_RESET_OFFSET = "reset_offset_minutes"
        const val KEY_LAST_EXPORT = "last_export_at"
        const val KEY_LAST_IMPORT = "last_import_at"
    }
}
