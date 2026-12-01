package app.nanahower.everday.data

import app.nanahower.everday.core.Record
import app.nanahower.everday.core.RecordStore
import java.time.LocalDate

/**
 * [RecordStore] 的 Room 实现。
 *
 * 记录量极小（10 年约 7300 条），因此每次查询都直接读库，不做额外缓存。
 * 方法为阻塞调用，必须在非主线程使用。
 */
class RoomRecordStore(private val dao: RecordDao) : RecordStore {

    override fun upsert(record: Record) {
        dao.upsert(record.toEntity())
    }

    override fun all(): List<Record> = dao.all().map { it.toRecord() }

    override fun find(user: String, date: LocalDate): Record? =
        dao.find(user, date.toString())?.toRecord()

    /** 导入数据包时批量写入。 */
    override fun upsertAll(records: List<Record>) {
        dao.upsertAll(records.map { it.toEntity() })
    }
}
