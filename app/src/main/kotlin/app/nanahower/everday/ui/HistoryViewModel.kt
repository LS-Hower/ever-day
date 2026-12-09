package app.nanahower.everday.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
import app.nanahower.everday.image.DailyImageSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicInteger

data class HistoryUiState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val seed: Long = 0L,
    val quote: String = "",
    val myCheckedAt: String? = null,
    val recordValue: Int = 0,
    val isFuture: Boolean = false,
    val image: ImageBitmap? = null,
)

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    /** 快速翻页时丢弃过期请求的结果。 */
    private val requestToken = AtomicInteger(0)

    init {
        show(LocalDate.now())
    }

    fun previousDay() = show(_state.value.date.minusDays(1))

    fun nextDay() = show(_state.value.date.plusDays(1))

    fun backToToday() = show(LocalDate.now())

    /**
     * 读库与取图片放在**同一个**协程里顺序执行，只有这一个协程写状态。
     *
     * 早先两者并发，图片先完成写入后被读库结果覆盖，导致缓存过的图片变空白。
     */
    fun show(date: LocalDate) {
        val token = requestToken.incrementAndGet()
        _state.value = _state.value.copy(date = date, loading = true)

        viewModelScope.launch(Dispatchers.IO) {
            val detail = readDetail(date)
            if (token != requestToken.get()) return@launch
            _state.value = detail
            if (token != requestToken.get()) return@launch

            val source = DailyImageSources.byId(container.settings.imageSourceId)
            val image = runCatching { source.load(date, detail.seed) }.getOrNull()
            if (token != requestToken.get()) return@launch

            _state.value = _state.value.copy(image = image)
        }
    }

    /** 在 IO 线程调用。 */
    private fun readDetail(date: LocalDate): HistoryUiState {
        val zone = ZoneId.systemDefault()
        val deviceId = container.settings.deviceId

        val mine = container.checkInService.recordOf(deviceId, date)
        val seed = Seed.relativeDay(date)

        return HistoryUiState(
            loading = false,
            date = date,
            seed = seed,
            quote = QuotePickerV1.pick(seed, PlaceholderQuotes.all),
            myCheckedAt = mine?.checkedAt?.atZone(zone)?.format(TIME),
            recordValue = container.checkInService.recordValueAt(deviceId, date),
            isFuture = date.isAfter(LocalDate.now(zone)),
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HistoryViewModel(container) as T
    }

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
