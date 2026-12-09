package app.nanahower.everday.core

import java.time.Instant

/**
 * 导出/导入数据包（需求 §4.4、规范 docs/data-package.md）。
 *
 * 纯逻辑：不碰文件系统、不碰 Android API，文件读写由 app 层负责。
 */
class PackageTransferService(
    private val store: RecordStore,
    private val appVersion: String,
) {

    fun export(
        deviceId: String,
        generatedAt: Instant = Instant.now(),
        scope: Scope = Scope.FULL,
    ): DataPackage = DataPackage(
        generatedAt = generatedAt.truncatedTo(java.time.temporal.ChronoUnit.SECONDS),
        generator = Generator(app = "ever-day", appVersion = appVersion),
        deviceId = deviceId,
        scope = scope,
        algorithms = mapOf(
            "image" to ArtImageV1.VERSION,
            "quote" to QuotePickerV1.VERSION,
            "streak" to StreakV1.VERSION,
        ),
        records = store.all().sortedWith(compareBy({ it.date }, { it.user })),
    )

    fun exportText(
        deviceId: String,
        generatedAt: Instant = Instant.now(),
        scope: Scope = Scope.FULL,
    ): String = PackageCodec.encode(export(deviceId, generatedAt, scope))

    /**
     * 解码并合并一个数据包。硬校验失败会抛 [PackageFormatException]，此时本地数据不变。
     *
     * @param previousImportedGeneratedAt 上一次成功导入的包时间，用于提示“导入了旧包”。
     */
    fun import(
        pkg: DataPackage,
        previousImportedGeneratedAt: Instant? = null,
    ): ImportReport {
        val local = store.all()
        val localByKey = local.associateBy { it.user to it.date }

        var added = 0
        var replaced = 0
        var unchanged = 0
        val changed = ArrayList<Record>()

        for (record in pkg.records) {
            val current = localByKey[record.user to record.date]
            when {
                current == null -> {
                    added += 1
                    changed += record
                }
                RecordMerge.less(record, current) -> {
                    replaced += 1
                    changed += record
                }
                else -> unchanged += 1
            }
        }

        if (changed.isNotEmpty()) {
            store.upsertAll(changed)
        }

        return ImportReport(
            added = added,
            replaced = replaced,
            unchanged = unchanged,
            warnings = collectWarnings(pkg, previousImportedGeneratedAt),
        )
    }

    fun importText(
        text: String,
        previousImportedGeneratedAt: Instant? = null,
    ): ImportReport = import(PackageCodec.decode(text), previousImportedGeneratedAt)

    private fun collectWarnings(pkg: DataPackage, previousImportedGeneratedAt: Instant?): List<String> {
        val warnings = LinkedHashSet<String>()

        val mismatch = pkg.records.count { record ->
            // 记录自带的开始延迟（分钟）可以用来判断：打卡时刻不该早于该日窗口的起点。
            record.checkedAt.isBefore(
                CheckInWindow.startOf(record.date, record.tzOffsetMinutes, record.resetOffsetMinutes / 60),
            )
        }
        if (mismatch > 0) {
            warnings += "有 $mismatch 条记录的时刻与归属日期不一致，可能是设备时钟或时区异常"
        }

        if (previousImportedGeneratedAt != null && pkg.generatedAt.isBefore(previousImportedGeneratedAt)) {
            warnings += "这个数据包比上次导入的更旧，可能不是最新数据"
        }

        if (compareVersions(pkg.generator.appVersion, appVersion) > 0) {
            warnings += "数据包来自更新版本的应用（${pkg.generator.appVersion}），建议升级后再导入"
        }

        return warnings.toList()
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.split('.').map { it.toIntOrNull() ?: 0 }
        val right = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrElse(index) { 0 }
            val r = right.getOrElse(index) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }
}

data class ImportReport(
    val added: Int,
    val replaced: Int,
    val unchanged: Int,
    val warnings: List<String>,
) {
    val total: Int get() = added + replaced + unchanged

    fun summary(): String {
        val parts = buildList {
            if (added > 0) add("新增 $added 条")
            if (replaced > 0) add("更新 $replaced 条")
            if (unchanged > 0) add("无变化 $unchanged 条")
        }
        return if (parts.isEmpty()) "数据包是空的，没有记录" else "导入完成：" + parts.joinToString("，")
    }
}
