package app.nanahower.everday.ui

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

data class ImageSourceItem(
    val id: String,
    val name: String,
    val requiresNetwork: Boolean,
    val deprecated: Boolean,
)

data class SettingsUiState(
    val loading: Boolean = true,
    val deviceId: String = "",
    val resetOffsetMinutes: Int = 0,
    val pendingResetOffsetMinutes: Int? = null,
    val pendingEffectiveFrom: String? = null,
    val themeIndex: Int = 0,
    val imageSourceId: String = "",
    val imageSources: List<ImageSourceItem> = emptyList(),
    val lastExportAt: String? = null,
    val lastImportAt: String? = null,
    val message: String? = null,
) {
    val resetOffsetHours: Int get() = resetOffsetMinutes / 60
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
                return@launch
            }

            val effectiveFrom = ResetOffsetPlan.nextWindowStart(now, tzOffsetMinutes, current)
            settings.pendingResetOffsetMinutes = target
            settings.pendingResetOffsetEffectiveFromMillis = effectiveFrom.toEpochMilli()
            _state.value = readState().copy(
                message = "已预约：新的重置时间将在 " + effectiveFrom.atZone(zone).format(STAMP) + " 生效",
            )
        }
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
        }
    }

    fun setTheme(index: Int) {
        val safe = index.coerceIn(0, ThemeOptions.lastIndex)
        container.settings.themeIndex = safe
        _state.value = _state.value.copy(themeIndex = safe)
    }

    fun setImageSource(id: String) {
        container.settings.imageSourceId = container.imageSources.byId(id).id
        _state.value = _state.value.copy(imageSourceId = container.settings.imageSourceId)
    }

    private fun readState(): SettingsUiState {
        val settings = container.settings
        val zone = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val effective = settings.effectiveResetOffsetMinutes(nowMillis)

        return SettingsUiState(
            loading = false,
            deviceId = settings.deviceId,
            resetOffsetMinutes = effective,
            pendingResetOffsetMinutes = settings.pendingResetOffsetMinutes,
            pendingEffectiveFrom = settings.pendingResetOffsetEffectiveFromMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            themeIndex = settings.themeIndex,
            imageSourceId = container.imageSources.byId(settings.imageSourceId).id,
            imageSources = container.imageSources.all.map {
                ImageSourceItem(
                    id = it.id,
                    name = it.displayName,
                    requiresNetwork = it.requiresNetwork,
                    deprecated = it.deprecated,
                )
            },
            lastExportAt = settings.lastExportAtEpochMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            lastImportAt = settings.lastImportGeneratedAtEpochMillis
                ?.let { Instant.ofEpochMilli(it).atZone(zone).format(STAMP) },
            message = _state.value.message,
        )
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
