package app.nanahower.everday.ui

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.ResetOffsetPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class SettingsUiState(
    val loading: Boolean = true,
    val deviceId: String = "",
    val peerDeviceId: String? = null,
    val resetOffsetMinutes: Int = 0,
    val pendingResetOffsetMinutes: Int? = null,
    val pendingEffectiveFrom: String? = null,
    val themeIndex: Int = 0,
    val lastExportAt: String? = null,
    val lastImportAt: String? = null,
    val reminderEnabled: Boolean = true,
    val reminderIntervalHours: Int = 3,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 8 * 60,
    val nextReminderAt: String? = null,
    val exactAlarmAllowed: Boolean = true,
    val notificationsAllowed: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val message: String? = null,
) {
    val resetOffsetHours: Int get() = resetOffsetMinutes / 60
    val quietStartLabel: String get() = quietLabel(quietStartMinutes)
    val quietEndLabel: String get() = quietLabel(quietEndMinutes)

    private fun quietLabel(minutes: Int): String =
        "%02d:%02d".format(minutes / 60, minutes % 60)
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = readState()
        }
    }

    /**
     * 修改重置时间。按需求 §5.3，改动从下一个窗口开始生效，
     * 以免在窗口末尾改设置把“今天”的归属日期改掉。
     */
    fun setResetOffsetHours(hours: Int) {
        val clamped = hours.coerceIn(0, 23)
        viewModelScope.launch(Dispatchers.IO) {
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            val tzOffsetMinutes = now.atZone(zone).offset.totalSeconds / 60
            val settings = container.settings
            val current = settings.effectiveResetOffsetMinutes(now.toEpochMilli())
            val target = clamped * 60

            if (target == current) {
                settings.pendingResetOffsetMinutes = null
                settings.pendingResetOffsetEffectiveFromMillis = null
                _state.value = readState().copy(message = "重置时间已恢复为当前生效值")
                rescheduleReminders()
                return@launch
            }

            val effectiveFrom = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes, current)
            settings.pendingResetOffsetMinutes = target
            settings.pendingResetOffsetEffectiveFromMillis = effectiveFrom.toEpochMilli()
            _state.value = readState().copy(
                message = "已预约：新的重置时间将在 " + effectiveFrom.atZone(zone).format(STAMP) + " 生效",
            )
            rescheduleReminders()
        }
    }

    fun setTheme(index: Int) {
        val safe = index.coerceIn(0, ThemeOptions.lastIndex)
        container.settings.themeIndex = safe
        _state.value = _state.value.copy(themeIndex = safe)
    }

    /** 取消尚未生效的重置时间预约，当前生效值不变。 */
    fun cancelPendingReset() {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = container.settings
            if (settings.pendingResetOffsetMinutes == null) {
                _state.value = readState().copy(message = "没有待生效的预约")
                return@launch
            }
            settings.pendingResetOffsetMinutes = null
            settings.pendingResetOffsetEffectiveFromMillis = null
            _state.value = readState().copy(message = "已取消重置时间的预约")
            rescheduleReminders()
        }
    }

    fun unpair() {
        container.settings.peerDeviceId = null
        _state.value = readState().copy(message = "已解除配对，历史记录仍保留在本机")
    }

    /** 系统设置页打不开时的兜底文字提示。 */
    fun showBatteryHint() {
        _state.value = _state.value.copy(
            message = "请在系统设置 → 电池 → 电池优化 中把 ever-day 设为“不优化”",
        )
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            container.settings.reminderEnabled = enabled
            if (enabled) {
                container.reminderScheduler.ensureScheduled()
            } else {
                container.reminderScheduler.cancel()
            }
            _state.value = readState()
        }
    }

    fun setReminderIntervalHours(hours: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            container.settings.reminderIntervalHours = hours
            rescheduleReminders()
            _state.value = readState()
        }
    }

    fun setQuietStart(minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            container.settings.quietStartMinutes = minutes
            rescheduleReminders()
            _state.value = readState()
        }
    }

    fun setQuietEnd(minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            container.settings.quietEndMinutes = minutes
            rescheduleReminders()
            _state.value = readState()
        }
    }

    private fun rescheduleReminders() {
        if (container.settings.reminderEnabled) {
            container.reminderScheduler.ensureScheduled()
        }
    }

    private fun readState(): SettingsUiState {
        val settings = container.settings
        val zone = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val effective = settings.effectiveResetOffsetMinutes(nowMillis)

        return SettingsUiState(
            loading = false,
            deviceId = settings.deviceId,
            peerDeviceId = settings.peerDeviceId,
            resetOffsetMinutes = effective,
            pendingResetOffsetMinutes = settings.pendingResetOffsetMinutes,
            pendingEffectiveFrom = settings.pendingResetOffsetEffectiveFromMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            themeIndex = settings.themeIndex,
            lastExportAt = settings.lastExportAtEpochMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            lastImportAt = settings.lastImportGeneratedAtEpochMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            reminderEnabled = settings.reminderEnabled,
            reminderIntervalHours = settings.reminderIntervalHours,
            quietStartMinutes = settings.quietStartMinutes,
            quietEndMinutes = settings.quietEndMinutes,
            nextReminderAt = settings.nextReminderAtMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            exactAlarmAllowed = container.reminderScheduler.canScheduleExactAlarms(),
            notificationsAllowed = NotificationManagerCompat
                .from(container.applicationContext)
                .areNotificationsEnabled(),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(),
            message = _state.value.message,
        )
    }

    /** 是否已经被排除在电池优化之外；Android 6 以下没有这个概念，直接视为已允许。 */
    private fun isIgnoringBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val powerManager = container.applicationContext
            .getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return powerManager.isIgnoringBatteryOptimizations(container.applicationContext.packageName)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(container) as T
    }

    private companion object {
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    }
}
