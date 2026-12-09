package app.nanahower.everday.ui

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.nanahower.everday.AppContainer
import app.nanahower.everday.core.BackupReminder
import app.nanahower.everday.core.CheckInOutcome
import app.nanahower.everday.core.DayWindow
import app.nanahower.everday.core.PackageCodec
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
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
    val checkedAtLocal: String? = null,
    val recordValue: Int = 0,
    val totalCheckedDays: Int = 0,
    val image: ImageBitmap? = null,
    /** 可以补签的日期（通常是昨天）；null 表示没有可补签的日子。 */
    val backfillDate: LocalDate? = null,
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
            loadImage(next.date, next.seed)
        }
    }

    /** [target] 为空表示给当天打卡，否则是补签。 */
    fun checkIn(target: LocalDate? = null) {
        if (!inFlight.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val offsetMinutes = now.atZone(zone).offset.totalSeconds / 60
                val resetOffsetMinutes = container.settings.effectiveResetOffsetMinutes(now.toEpochMilli())

                val outcome = container.checkInService.checkIn(
                    user = container.settings.deviceId,
                    now = now,
                    tzOffsetMinutes = offsetMinutes,
                    resetOffsetMinutes = resetOffsetMinutes,
                    targetDate = target,
                )

                val next = readState()
                _state.value = next.copy(
                    image = _state.value.image.takeIf { _state.value.seed == next.seed },
                    message = when (outcome) {
                        is CheckInOutcome.Recorded ->
                            if (outcome.backfilled) "已补签 ${outcome.record.date}" else null
                        is CheckInOutcome.AlreadyChecked ->
                            if (outcome.backfilled) "这一天已经打过卡了" else null
                        CheckInOutcome.Closed -> "这一天已经截止，不能补签了"
                    },
                )
                loadImage(next.date, next.seed)
            } finally {
                inFlight.set(false)
            }
        }
    }

    /** 生成当日分享图并写入系统相册。 */
    fun shareToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _state.value
            val source = container.imageSources.byId(container.settings.imageSourceId)
            val message = runCatching {
                val bitmap = ShareCard.render(
                    date = snapshot.date,
                    checkedTime = snapshot.checkedAtLocal,
                    recordValue = snapshot.recordValue,
                    totalCheckedDays = snapshot.totalCheckedDays,
                    image = snapshot.image,
                    quote = snapshot.quote,
                    sourceName = source.displayName,
                    credit = source.credit(snapshot.date),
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

    fun suggestedExportName(): String {        val stamp = java.time.LocalDateTime.now()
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
                _state.value = readState().copy(message = message, image = _state.value.image)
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
                _state.value = next.copy(message = message)
                loadImage(next.date, next.seed)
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

        val date = DayWindow.attributionDate(now, offsetMinutes, resetOffsetMinutes)
        val record = container.checkInService.recordOf(deviceId, date)
        val totalCheckedDays = container.checkInService.totalCheckedDays(deviceId)

        return TodayUiState(
            loading = false,
            date = date,
            seed = Seed.relativeDay(date),
            quote = QuotePickerV1.pick(Seed.relativeDay(date), PlaceholderQuotes.all),
            checkedAtLocal = record?.checkedAt
                ?.atZone(zone)
                ?.format(DateTimeFormatter.ofPattern("HH:mm")),
            recordValue = container.checkInService.recordValueAt(deviceId, date),
            totalCheckedDays = totalCheckedDays,
            backfillDate = container.checkInService.backfillCandidate(
                user = deviceId,
                now = now,
                tzOffsetMinutes = offsetMinutes,
                resetOffsetMinutes = resetOffsetMinutes,
            ),
            exportReminder = BackupReminder.message(
                lastExportAt = container.settings.lastExportAtEpochMillis?.let { Instant.ofEpochMilli(it) },
                now = now,
                hasRecords = totalCheckedDays > 0,
            ),
            message = _state.value.message,
        )
    }

    private fun loadImage(date: LocalDate, seed: Long) {
        val source = container.imageSources.byId(container.settings.imageSourceId)
        viewModelScope.launch(Dispatchers.IO) {
            val image = runCatching { source.load(date) }.getOrNull()
            if (_state.value.seed == seed) {
                _state.value = _state.value.copy(image = image)
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TodayViewModel(container) as T
    }
}
