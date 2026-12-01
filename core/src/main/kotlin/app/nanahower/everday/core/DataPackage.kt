package app.nanahower.everday.core

import java.time.Instant

/** 数据包用途：全量或增量（增量只是体积优化，导入方不得假设完整性）。 */
enum class Scope(val wire: String) {
    FULL("full"),
    INCREMENTAL("incremental");

    companion object {
        fun fromWire(value: String): Scope? = entries.firstOrNull { it.wire == value }
    }
}

data class Generator(val app: String, val appVersion: String)

/**
 * 一个数据包（规范 docs/data-package.md）。
 */
data class DataPackage(
    val generatedAt: Instant,
    val generator: Generator,
    val deviceId: String,
    val scope: Scope,
    val algorithms: Map<String, Int> = emptyMap(),
    val records: List<Record>,
    val formatVersion: Int = PackageCodec.FORMAT_VERSION,
)

/** 数据包不合法。导入时属于「硬校验失败」，整包拒绝、不写入任何记录。 */
class PackageFormatException(message: String) : Exception(message)
