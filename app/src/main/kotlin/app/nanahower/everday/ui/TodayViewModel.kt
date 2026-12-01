package app.nanahower.everday.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.BackupReminder
import app.nanahower.everday.core.DayWindow
import app.nanahower.everday.core.PackageCodec
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
import app.nanahower.everday.data.PackageFileIo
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
    val peerStatus: String = "对方：还没配对",
    val peerDataUpdatedAt: String? = null,
    val image: androidx.compose.ui.graphics.ImageBitmap? = null,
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
            // 同一天的图片已经在内存里时不要清空，避免刷新时闪一下空白。
            _state.value = next.copy(image = _state.value.image.takeIf { _state.value.seed == next.seed })
            loadImage(next.seed)
        }
    }

    fun checkIn() {
        if (!inFlight.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val offsetMinutes = now.atZone(zone).offset.totalSeconds / 60
                container.checkInService.checkIn(
                    user = container.settings.deviceId,
                    now = now,
                    tzOffsetMinutes = offsetMinutes,
                    resetOffsetMinutes = container.settings.effectiveResetOffsetMinutes(now.toEpochMilli()),
                )
                val next = readState()
                _state.value = next
                loadImage(next.seed)
                // 打卡后当天的提醒就不需要了，重排到下一个窗口。
                container.reminderScheduler.ensureScheduled()
            } finally {
                inFlight.set(false)
            }
        }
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
                _state.value = readState().copy(message = message)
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
                val previous = container.settings.lastImportGeneratedAtEpochMillis
                    ?.let { Instant.ofEpochMilli(it) }
                val report = container.packageTransfer.import(pkg, previous)
                container.settings.lastImportGeneratedAtEpochMillis = pkg.generatedAt.toEpochMilli()

                // 配对界面做出来之前，用第一个导入的包来确认"对方是谁"。
                if (container.settings.peerDeviceId == null && pkg.deviceId != container.settings.deviceId) {
                    container.settings.peerDeviceId = pkg.deviceId
                }

                val summary = report.summary()
                if (report.warnings.isEmpty()) {
                    summary
                } else {
                    summary + "；" + report.warnings.joinToString("；")
                }
            }.onSuccess { message ->
                _state.value = readState().copy(message = message)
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
        val resetOffsetMinutes = container.settings.effectiveResetOffsetMinutes(now.toEpochMilli())
        val deviceId = container.settings.deviceId
        val peerId = container.settings.peerDeviceId

        val date = DayWindow.attributionDate(now, offsetMinutes, resetOffsetMinutes)
        val record = container.checkInService.recordOf(deviceId, date)

        val peerStatus = when {
            peerId == null -> "对方：还没配对"
            else -> {
                val peerRecord = container.checkInService.recordOf(peerId, date)
                if (peerRecord == null) {
                    "对方：今天还没打卡"
                } else {
                    "对方：已打卡 " + peerRecord.checkedAt.atZone(zone)
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                }
            }
        }

        val totalCheckedDays = container.checkInService.totalCheckedDays(deviceId)

        return TodayUiState(
            loading = false,
            date = date,
            seed = Seed.relativeDay(date),
            quote = QuotePickerV1.pick(Seed.relativeDay(date), placeholders),
            checkedAtLocal = record?.checkedAt
                ?.atZone(zone)
                ?.format(DateTimeFormatter.ofPattern("HH:mm")),
            recordValue = container.checkInService.recordValueAt(deviceId, date),
            totalCheckedDays = totalCheckedDays,
            peerStatus = peerStatus,
            peerDataUpdatedAt = container.settings.lastImportGeneratedAtEpochMillis?.let {
                Instant.ofEpochMilli(it).atZone(zone)
                    .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
            },
            exportReminder = BackupReminder.message(
                lastExportAt = container.settings.lastExportAtEpochMillis?.let { Instant.ofEpochMilli(it) },
                now = now,
                hasRecords = totalCheckedDays > 0,
            ),
            message = _state.value.message,
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TodayViewModel(container) as T
    }

    private fun loadImage(seed: Long) {
        viewModelScope.launch(Dispatchers.Default) {
            val image = ArtImageRenderer.render(seed)
            if (_state.value.seed == seed) {
                _state.value = _state.value.copy(image = image)
            }
        }
    }

    private companion object {
        // 文案库在实现每日一句话 v1 时替换为真正的预置库（按版本冻结）。
        val placeholders = PlaceholderQuotes.all
    }
}
