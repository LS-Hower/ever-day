package app.nanahower.everday.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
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
    val peerCheckedAt: String? = null,
    val peerKnown: Boolean = false,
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
     * 读库与渲染图片放在**同一个**协程里顺序执行。
     *
     * 早先两者并发，渲染先完成写入了图片，随后读库结果（image 为 null）把状态整个覆盖，
     * 缓存过的图片因此会变成空白——这正是“看过的图片回来再看就空白”的原因。
     * 现在只有这一个协程写状态，且每次都带上图片。
     */
    fun show(date: LocalDate) {
        val token = requestToken.incrementAndGet()
        _state.value = _state.value.copy(date = date, loading = true)

        viewModelScope.launch(Dispatchers.IO) {
            val detail = readDetail(date)
            if (token != requestToken.get()) return@launch

            // 先出文字，图片正在渲染时保持占位。
            _state.value = detail
            if (token != requestToken.get()) return@launch

            val image = ArtImageRenderer.render(detail.seed)
            if (token != requestToken.get()) return@launch

            _state.value = _state.value.copy(image = image)
        }
    }

    /** 在 IO 线程调用。 */
    private fun readDetail(date: LocalDate): HistoryUiState {
        val zone = ZoneId.systemDefault()
        val deviceId = container.settings.deviceId
        val peerId = container.settings.peerDeviceId

        val mine = container.checkInService.recordOf(deviceId, date)
        val peer = peerId?.let { container.checkInService.recordOf(it, date) }
        val seed = Seed.relativeDay(date)

        return HistoryUiState(
            loading = false,
            date = date,
            seed = seed,
            quote = QuotePickerV1.pick(seed, PlaceholderQuotes.all),
            myCheckedAt = mine?.checkedAt?.atZone(zone)?.format(TIME),
            peerCheckedAt = peer?.checkedAt?.atZone(zone)?.format(TIME),
            peerKnown = peerId != null,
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
