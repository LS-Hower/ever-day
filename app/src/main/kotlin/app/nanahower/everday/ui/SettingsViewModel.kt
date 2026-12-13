package app.nanahower.everday.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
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
    val startDelayHours: Int = 0,
    val endDelayHours: Int = 24,
    val themeIndex: Int = 0,
    val enabledSourceIds: List<String> = emptyList(),
    val imageSources: List<ImageSourceItem> = emptyList(),
    val lastExportAt: String? = null,
    val lastImportAt: String? = null,
    val quoteDataInfo: String = "",
    val message: String? = null,
) {
    /** 例如「10 日 08:00」不太直观，这里只给小时描述。 */
    val windowSummary: String
        get() {
            val start = "%02d:00".format(startDelayHours)
            val end = when {
                endDelayHours == 24 -> "次日 24:00"
                else -> "次日 %02d:00".format(endDelayHours)
            }
            return "第 D 天 $start 开始，$end 结束"
        }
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

    /** 立即生效，没有预约。 */
    fun setStartDelay(hours: Int) {
        container.settings.startDelayHours = hours
        _state.value = readState().copy(message = "已把开始时间调整为 ${hours.coerceIn(0, 23)} 小时")
    }

    /** 立即生效，没有预约。 */
    fun setEndDelay(hours: Int) {
        container.settings.endDelayHours = hours
        _state.value = readState().copy(message = "已把结束时间调整为 ${hours.coerceIn(0, 24)} 小时")
    }

    fun setTheme(index: Int) {
        val safe = index.coerceIn(0, ThemeOptions.lastIndex)
        container.settings.themeIndex = safe
        _state.value = _state.value.copy(themeIndex = safe)
    }

    /** 多选图源：至少保留一个。 */
    fun toggleImageSource(id: String) {
        val source = container.imageSources.byId(id)
        val current = container.imageSources.resolveEnabled(container.settings.enabledImageSourceIds)
            .map { it.id }

        val next = if (source.id in current) {
            if (current.size == 1) {
                _state.value = _state.value.copy(message = "至少要保留一个图源")
                return
            }
            current - source.id
        } else {
            current + source.id
        }

        container.settings.enabledImageSourceIds = next
        _state.value = readState().copy(message = "已启用 ${next.size} 个图源")
    }

    private fun readState(): SettingsUiState {
        val settings = container.settings
        val zone = ZoneId.systemDefault()

        return SettingsUiState(
            loading = false,
            deviceId = settings.deviceId,
            startDelayHours = settings.startDelayHours,
            endDelayHours = settings.endDelayHours,
            themeIndex = settings.themeIndex,
            enabledSourceIds = container.imageSources
                .resolveEnabled(settings.enabledImageSourceIds)
                .map { it.id },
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
            quoteDataInfo = container.quotes.manifest()?.let {
                val draft = if (it.version == 0) " · 草稿" else ""
                "${it.count} 条 · 一言 ${it.bundleVersion}$draft"
            } ?: "未内置",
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
