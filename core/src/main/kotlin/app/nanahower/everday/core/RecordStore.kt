package app.nanahower.everday.core

import java.time.LocalDate

/**
 * 打卡记录的存储抽象。
 *
 * 放在 core 里，是为了让打卡逻辑能被纯 JVM 测试覆盖；
 * Android 侧由 Room 实现（见 app 模块的 RoomRecordStore）。
 */
interface RecordStore {

    /** 写入或覆盖一条记录。 */
    fun upsert(record: Record)

    /** 批量写入；默认逐条写入，实现方可覆盖以获得事务性批量写。 */
    fun upsertAll(records: List<Record>) {
        records.forEach(::upsert)
    }

    fun all(): List<Record>

    fun find(user: String, date: LocalDate): Record?
}

/** 内存实现，仅用于测试与预览。 */
class InMemoryRecordStore(initial: Collection<Record> = emptyList()) : RecordStore {

    private val records = LinkedHashMap<Pair<String, LocalDate>, Record>()

    init {
        initial.forEach { records[it.user to it.date] = it }
    }

    override fun upsert(record: Record) {
        records[record.user to record.date] = record
    }

    override fun all(): List<Record> = records.values.toList()

    override fun find(user: String, date: LocalDate): Record? = records[user to date]
}
