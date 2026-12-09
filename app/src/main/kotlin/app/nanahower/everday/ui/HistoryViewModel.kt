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

enum class ImageLoadState { Idle, Loading, Loaded, Unavailable, Failed }

data class HistoryUiState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val quote: String = "",
    val myCheckedAt: String? = null,
    val recordValue: Int = 0,
    val isFuture: Boolean = false,
    val image: ImageBitmap? = null,
    val imageState: ImageLoadState = ImageLoadState.Idle,
    /** 联网图源的真实历史记录：不自动抓取，等用户点一下。 */
    val canLoadOnDemand: Boolean = false,
    val sourceName: String = "",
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

    /** 用户点“加载当日图片”时调用。 */
    fun loadImageOnDemand() {
        val date = _state.value.date
        val token = requestToken.get()
        viewModelScope.launch(Dispatchers.IO) {
            loadImage(date, token)
        }
    }

    fun show(date: LocalDate) {
        val token = requestToken.incrementAndGet()
        _state.value = _state.value.copy(date = date, loading = true, image = null, imageState = ImageLoadState.Idle)

        viewModelScope.launch(Dispatchers.IO) {
            val detail = readDetail(date)
            if (token != requestToken.get()) return@launch

            val source = container.imageSources.byId(container.settings.imageSourceId)
            val cached = runCatching { source.cached(date) }.getOrNull()
            val autoLoad = !source.requiresNetwork || date == LocalDate.now()

            _state.value = detail.copy(
                image = cached,
                imageState = if (cached != null) ImageLoadState.Loaded else ImageLoadState.Idle,
                canLoadOnDemand = cached == null && !autoLoad,
                sourceName = source.displayName,
            )

            if (cached == null && autoLoad) {
                loadImage(date, token)
            }
        }
    }

    /** 在 IO 线程调用；[token] 用于丢弃过期结果。 */
    private suspend fun loadImage(date: LocalDate, token: Int) {
        val source = container.imageSources.byId(container.settings.imageSourceId)
        if (_state.value.date == date) {
            _state.value = _state.value.copy(imageState = ImageLoadState.Loading, canLoadOnDemand = false)
        }

        val result = runCatching { source.load(date) }
        if (token != requestToken.get()) return

        val image = result.getOrNull()
        val state = when {
            image != null -> ImageLoadState.Loaded
            result.isFailure -> ImageLoadState.Failed
            else -> ImageLoadState.Unavailable
        }

        _state.value = _state.value.copy(
            image = image,
            imageState = state,
            canLoadOnDemand = image == null && source.requiresNetwork,
        )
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
