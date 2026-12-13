package app.nanahower.everday.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.BackupReminder
import app.nanahower.everday.core.CheckInOutcome
import app.nanahower.everday.core.CheckInWindow
import app.nanahower.everday.core.PackageCodec
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
import app.nanahower.everday.core.WindowState
import app.nanahower.everday.data.PackageFileIo
import app.nanahower.everday.share.GallerySaver
import app.nanahower.everday.share.ShareCard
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
    val quoteFrom: String? = null,
    val checkedAtLocal: String? = null,
    val recordValue: Int = 0,
    val totalCheckedDays: Int = 0,
    /** 所有已启用的图源及其当日图片，顺序即设置里的顺序。 */
    val images: List<SourceImage> = emptyList(),
    /** 今天这一天的窗口状态。 */
    val windowState: WindowState = WindowState.Open,
    /** 今天窗口的起止时刻，用于界面提示。 */
    val windowStartLabel: String = "",
    val windowEndLabel: String = "",
    /** 仍然开放、尚未打卡的过去日期（可补签），从近到远。 */
    val backfills: List<LocalDate> = emptyList(),
    val exportReminder: String? = null,
    val message: String? = null,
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
            val next = readState()
            _state.value = withPreservedImages(next)
            loadImages(next.date)
        }
    }

    /**
     * 同一天刷新时保留已经加载好的图片，避免闪一下空白；
     * 日期变了就整份换新。
     */
    private fun withPreservedImages(next: TodayUiState): TodayUiState {
        val previous = _state.value
        if (previous.date != next.date) return next

        return next.copy(
            images = next.images.map { fresh ->
                previous.images.firstOrNull { it.sourceId == fresh.sourceId && it.image != null }
                    ?.let { fresh.copy(image = it.image, credit = it.credit, state = it.state) }
                    ?: fresh
            },
        )
    }

    /** [target] 为要打卡的归属日期：今天，或某个仍开放的过去日期（补签）。 */
    fun checkIn(target: LocalDate) {
        if (!inFlight.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val offsetMinutes = now.atZone(zone).offset.totalSeconds / 60

                val outcome = container.checkInService.checkIn(
                    user = container.settings.deviceId,
                    now = now,
                    tzOffsetMinutes = offsetMinutes,
                    startDelayHours = container.settings.startDelayHours,
                    endDelayHours = container.settings.endDelayHours,
                    targetDate = target,
                )

                val next = readState()
                _state.value = withPreservedImages(next).copy(
                    message = when (outcome) {
                        is CheckInOutcome.Recorded ->
                            if (outcome.backfilled) "已补签 ${outcome.record.date}" else null
                        is CheckInOutcome.AlreadyChecked ->
                            if (outcome.backfilled) "这一天已经打过卡了" else null
                        CheckInOutcome.Closed -> "这一天不在打卡时间内"
                    },
                )
                loadImages(next.date)
            } finally {
                inFlight.set(false)
            }
        }
    }

    /** 生成当日分享图并写入系统相册；已加载的图源都会出现在图上。 */
    fun shareToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _state.value
            val message = runCatching {
                val items = snapshot.images.mapNotNull { item ->
                    item.image?.let { ShareCard.Item(item.name, it, item.credit) }
                }
                val bitmap = ShareCard.render(
                    date = snapshot.date,
                    checkedTime = snapshot.checkedAtLocal,
                    recordValue = snapshot.recordValue,
                    totalCheckedDays = snapshot.totalCheckedDays,
                    items = items,
                    quote = snapshot.quote,
                    quoteFrom = snapshot.quoteFrom,
                )
                val saved = GallerySaver.save(
                    context = container.applicationContext,
                    bitmap = bitmap,
                    fileName = ShareCard.fileName(snapshot.date),
                )
                bitmap.recycle()
                if (saved) "已保存到相册，可以去聊天软件里分享了" else "保存失败，请检查相册权限"
            }.getOrElse { "生成分享图失败：${it.message ?: "未知错误"}" }

            _state.value = _state.value.copy(message = message)
        }
    }

    fun showMessage(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    fun suggestedExportName(): String {
        val stamp = java.time.LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val shortId = container.settings.deviceId.take(6)
        return "ever-day-$stamp-$shortId.everday"
    }

    fun exportTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val text = container.packageTransfer.exportText(container.settings.deviceId)
                val count = container.recordStore.all().size
                PackageFileIo.write(container.applicationContext, uri, text)
                container.settings.lastExportAtEpochMillis = System.currentTimeMillis()
                "已导出 $count 条记录"
            }.onSuccess { message ->
                _state.value = withPreservedImages(readState()).copy(message = message)
            }.onFailure { error ->
                _state.value = readState().copy(message = "导出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val text = PackageFileIo.read(container.applicationContext, uri)
                val pkg = PackageCodec.decode(text)
                // 导入前判断是不是“全新设备”：只有全新设备才继承备份里的身份。
                val wasEmpty = container.recordStore.all().isEmpty()

                val previous = container.settings.lastImportGeneratedAtEpochMillis
                    ?.let { Instant.ofEpochMilli(it) }
                val report = container.packageTransfer.import(pkg, previous)
                container.settings.lastImportGeneratedAtEpochMillis = pkg.generatedAt.toEpochMilli()

                val adopted = wasEmpty &&
                    pkg.deviceId != container.settings.deviceId &&
                    container.settings.adoptDeviceId(pkg.deviceId)

                val summary = report.summary()
                when {
                    report.warnings.isEmpty() && !adopted -> summary
                    report.warnings.isEmpty() -> "$summary；已继承备份里的设备标识"
                    adopted -> "$summary；已继承备份里的设备标识；" + report.warnings.joinToString("；")
                    else -> summary + "；" + report.warnings.joinToString("；")
                }
            }.onSuccess { message ->
                val next = readState()
                _state.value = withPreservedImages(next).copy(message = message)
                loadImages(next.date)
            }.onFailure { error ->
                _state.value = readState().copy(message = "导入失败：${error.message ?: "未知错误"}")
            }
        }
    }

    /** 在 IO 线程调用：Room 的 DAO 是阻塞式的。 */
    private fun readState(): TodayUiState {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val offsetMinutes = now.atZone(zone).offset.totalSeconds / 60
        val startDelay = container.settings.startDelayHours
        val endDelay = container.settings.endDelayHours
        val deviceId = container.settings.deviceId

        val today = LocalDate.now(zone)
        val record = container.checkInService.recordOf(deviceId, today)
        val totalCheckedDays = container.checkInService.totalCheckedDays(deviceId)
        val enabled = container.imageSources.resolveEnabled(container.settings.enabledImageSourceIds)

        val startLabel = CheckInWindow.startOf(today, offsetMinutes, startDelay)
            .atZone(zone)
            .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        val endLabel = CheckInWindow.endOf(today, offsetMinutes, endDelay)
            .atZone(zone)
            .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))

        val quote = QuotePickerV1.pickFor(today, container.quotes.quotes())

        return TodayUiState(
            loading = false,
            date = today,
            seed = Seed.relativeDay(today),
            quote = quote.text,
            quoteFrom = quote.from,
            checkedAtLocal = record?.checkedAt
                ?.atZone(zone)
                ?.format(DateTimeFormatter.ofPattern("HH:mm")),
            recordValue = container.checkInService.recordValueAt(deviceId, today),
            totalCheckedDays = totalCheckedDays,
            images = enabled.map {
                SourceImage(
                    sourceId = it.id,
                    name = it.displayName,
                    requiresNetwork = it.requiresNetwork,
                )
            },
            windowState = CheckInWindow.stateOf(today, now, offsetMinutes, startDelay, endDelay),
            windowStartLabel = startLabel,
            windowEndLabel = endLabel,
            backfills = container.checkInService.backfillCandidates(
                user = deviceId,
                now = now,
                tzOffsetMinutes = offsetMinutes,
                startDelayHours = startDelay,
                endDelayHours = endDelay,
                today = today,
            ),
            exportReminder = BackupReminder.message(
                lastExportAt = container.settings.lastExportAtEpochMillis?.let { Instant.ofEpochMilli(it) },
                now = now,
                hasRecords = totalCheckedDays > 0,
            ),
            message = _state.value.message,
        )
    }

    /** 每个启用的图源各拉一次；结果按 sourceId 合并回状态。 */
    private fun loadImages(date: LocalDate) {
        container.imageSources.resolveEnabled(container.settings.enabledImageSourceIds).forEach { source ->
            viewModelScope.launch(Dispatchers.IO) {
                updateSource(source.id, date) { it.copy(state = ImageLoadState.Loading) }

                val result = runCatching { source.load(date) }
                if (_state.value.date != date) return@launch

                val image = result.getOrNull()
                val state = when {
                    image != null -> ImageLoadState.Loaded
                    result.isFailure -> ImageLoadState.Failed
                    else -> ImageLoadState.Unavailable
                }
                val credit = runCatching { source.credit(date) }.getOrNull()

                updateSource(source.id, date) {
                    it.copy(image = image, state = state, credit = credit)
                }
            }
        }
    }

    private fun updateSource(sourceId: String, date: LocalDate, transform: (SourceImage) -> SourceImage) {
        val current = _state.value
        if (current.date != date) return
        _state.value = current.copy(
            images = current.images.map { if (it.sourceId == sourceId) transform(it) else it },
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TodayViewModel(container) as T
    }
}
