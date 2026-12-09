package app.nanahower.everday.data

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/**
 * 本机设置：设备标识、重置偏移（含待生效值）、主题、图片源、导入导出时间。
 *
 * 只用 SharedPreferences（数据就几个键），不引入额外的持久化框架。
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 本机设备标识，首次使用时生成并永久保存。 */
    var deviceId: String
        get() {
            prefs.getString(KEY_DEVICE_ID, null)?.let { return it }
            val generated = UUID.randomUUID().toString().replace("-", "").take(12)
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            return generated
        }
        private set(value) {
            prefs.edit().putString(KEY_DEVICE_ID, value).apply()
        }

    /**
     * 换机恢复时继承备份里的设备标识。
     *
     * 记录以 `deviceId` 归属，如果新机继续用自己的新 id，导入回来的历史就会“看不见”。
     * 只有在 [deviceId] 合法时才接受；非法输入直接忽略。
     */
    fun adoptDeviceId(id: String): Boolean {
        if (!id.matches(DEVICE_ID_PATTERN)) return false
        deviceId = id
        return true
    }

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

    /** 当前选择的每日图片源 id（多选，顺序即展示顺序）。 */
    var enabledImageSourceIds: List<String>
        get() {
            prefs.getString(KEY_ENABLED_SOURCES, null)?.let { raw ->
                val ids = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                if (ids.isNotEmpty()) return ids
            }
            // 旧版本只存了一个 id，迁移过来
            val legacy = prefs.getString(KEY_IMAGE_SOURCE, null) ?: DEFAULT_SOURCE_ID
            return listOf(legacy)
        }
        set(value) {
            val ids = value.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (ids.isEmpty()) return
            prefs.edit().putString(KEY_ENABLED_SOURCES, ids.joinToString(",")).apply()
        }

    var lastExportAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_EXPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_EXPORT, value ?: 0L).apply()

    /** 上次成功导入的数据包生成时间，用于提示“导入了更旧的包”。 */
    var lastImportGeneratedAtEpochMillis: Long?
        get() = prefs.getLong(KEY_LAST_IMPORT, 0L).takeIf { it > 0L }
        set(value) = prefs.edit().putLong(KEY_LAST_IMPORT, value ?: 0L).apply()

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
        const val KEY_RESET_OFFSET = "reset_offset_minutes"
        const val KEY_PENDING_RESET_OFFSET = "pending_reset_offset_minutes"
        const val KEY_PENDING_RESET_FROM = "pending_reset_offset_from"
        const val KEY_THEME_INDEX = "theme_index"
        const val KEY_IMAGE_SOURCE = "image_source_id"
        const val KEY_ENABLED_SOURCES = "enabled_image_source_ids"
        const val KEY_LAST_EXPORT = "last_export_at"
        const val KEY_LAST_IMPORT = "last_import_at"

        const val DEFAULT_SOURCE_ID = "abstract-v1"

        val DEVICE_ID_PATTERN = Regex("^[a-z0-9-]{6,32}$")
    }
}
