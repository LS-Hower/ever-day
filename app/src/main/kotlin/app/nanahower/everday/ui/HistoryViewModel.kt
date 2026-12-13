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
    val quoteFrom: String? = null,
    val myCheckedAt: String? = null,
    /** 这条记录是不是事后补的（打卡时刻晚于归属日期）。 */
    val backfilled: Boolean = false,
    val recordValue: Int = 0,
    val isFuture: Boolean = false,
    val image: ImageBitmap? = null,
    val imageState: ImageLoadState = ImageLoadState.Idle,
    /** 联网图源的真实历史记录：不自动抓取，等用户点一下。 */
    val canLoadOnDemand: Boolean = false,
    val sourceName: String = "",
    /** 所有可用的图源，供页面上的切换器使用。 */
    val availableSources: List<ImageSourceItem> = emptyList(),
    /** 当前正在查看的图源；只影响本页，不改全局设置。 */
    val selectedSourceId: String = "",
)

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    /** 快速翻页时丢弃过期请求的结果。 */
    private val requestToken = AtomicInteger(0)

    init {
        val firstEnabled = container.imageSources
            .resolveEnabled(container.settings.enabledImageSourceIds)
            .first()
        _state.value = _state.value.copy(
            selectedSourceId = firstEnabled.id,
            availableSources = container.imageSources.all.map {
                ImageSourceItem(
                    id = it.id,
                    name = it.displayName,
                    requiresNetwork = it.requiresNetwork,
                    deprecated = it.deprecated,
                )
            },
        )
        show(LocalDate.now())
    }

    /** 在历史页临时换一个图源看这一天；不写回设置。 */
    fun selectSource(id: String) {
        val source = container.imageSources.byId(id)
        if (source.id == _state.value.selectedSourceId) return
        _state.value = _state.value.copy(selectedSourceId = source.id)
        show(_state.value.date)
    }

    fun previousDay() = show(_state.value.date.minusDays(1))

    fun nextDay() = show(_state.value.date.plusDays(1))

    fun backToToday() = show(LocalDate.now())

    /** 设置变化后重新读当前这一天。 */
    fun refresh() = show(_state.value.date)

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

            val source = selectedSource()
            val cached = runCatching { source.cached(date) }.getOrNull()
            val autoLoad = !source.requiresNetwork || date == LocalDate.now()

            _state.value = detail.copy(
                image = cached,
                imageState = if (cached != null) ImageLoadState.Loaded else ImageLoadState.Idle,
                canLoadOnDemand = cached == null && !autoLoad,
                sourceName = source.displayName,
                // readDetail 新建了一份状态，这里必须把页面级的字段沿用下来
                availableSources = _state.value.availableSources,
                selectedSourceId = _state.value.selectedSourceId,
            )

            if (cached == null && autoLoad) {
                loadImage(date, token)
            }
        }
    }

    /** 在 IO 线程调用；[token] 用于丢弃过期结果。 */
    private suspend fun loadImage(date: LocalDate, token: Int) {
        val source = selectedSource()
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

    /** 当前查看用的图源：历史页的临时选择优先，其次才是设置里的默认值。 */
    private fun selectedSource() = container.imageSources.byId(_state.value.selectedSourceId)

    /** 在 IO 线程调用。 */
    private fun readDetail(date: LocalDate): HistoryUiState {
        val zone = ZoneId.systemDefault()
        val deviceId = container.settings.deviceId

        val mine = container.checkInService.recordOf(deviceId, date)
        val seed = Seed.relativeDay(date)
        val quote = QuotePickerV1.pick(seed, container.quotes.quotes())

        return HistoryUiState(
            loading = false,
            date = date,
            quote = quote.text,
            quoteFrom = quote.from,
            myCheckedAt = mine?.checkedAt?.atZone(zone)?.format(TIME),
            backfilled = mine != null && container.checkInService.isBackfilled(mine),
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
