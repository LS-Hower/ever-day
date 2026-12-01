package app.nanahower.everday.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.DayWindow
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

data class TodayUiState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val seed: Long = 0L,
    val quote: String = "",
    val checkedAtLocal: String? = null,
    val recordValue: Int = 0,
    val totalCheckedDays: Int = 0,
)

class TodayViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    private val inFlight = AtomicBoolean(false)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = readState()
        }
    }

    fun checkIn() {
        if (!inFlight.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val tzOffsetMinutes = now.atZone(zone).offset.totalSeconds / 60
                container.checkInService.checkIn(
                    user = container.settings.deviceId,
                    now = now,
                    tzOffsetMinutes = tzOffsetMinutes,
                    resetOffsetMinutes = container.settings.resetOffsetMinutes,
                )
                _state.value = readState()
            } finally {
                inFlight.set(false)
            }
        }
    }

    /** 在 IO 线程调用：Room 的 DAO 是阻塞式的。 */
    private fun readState(): TodayUiState {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val tzOffsetMinutes = now.atZone(zone).offset.totalSeconds / 60
        val resetOffsetMinutes = container.settings.resetOffsetMinutes
        val deviceId = container.settings.deviceId

        val date = DayWindow.attributionDate(now, tzOffsetMinutes, resetOffsetMinutes)
        val record = container.checkInService.recordOf(deviceId, date)

        return TodayUiState(
            loading = false,
            date = date,
            seed = Seed.relativeDay(date),
            quote = QuotePickerV1.pick(Seed.relativeDay(date), placeholders),
            checkedAtLocal = record?.checkedAt
                ?.atZone(zone)
                ?.format(DateTimeFormatter.ofPattern("HH:mm")),
            recordValue = container.checkInService.recordValueAt(deviceId, date),
            totalCheckedDays = container.checkInService.totalCheckedDays(deviceId),
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TodayViewModel(container) as T
    }

    private companion object {
        // 文案库在实现每日一句话 v1 时替换为真正的预置库（按版本冻结）。
        val placeholders = listOf(
            "把今天过成值得记住的一天。",
            "慢一点也没关系。",
            "连续不是天赋，是选择。",
            "今天也在这里。",
            "小事做久了，就成了自己的形状。",
        )
    }
}
