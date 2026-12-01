package app.nanahower.everday.core

import java.time.LocalDate

/**
 * 数据包合并（规范 §6）。
 *
 * 性质：幂等、收敛、单调（只增不删，冲突时取较早时刻）。
 */
object RecordMerge {

    data class Key(val user: String, val date: LocalDate)

    fun merge(local: Collection<Record>, incoming: Collection<Record>): List<Record> {
        val merged = LinkedHashMap<Key, Record>()
        (local.asSequence() + incoming.asSequence()).forEach { record ->
            val key = Key(record.user, record.date)
            val current = merged[key]
            if (current == null || less(record, current)) {
                merged[key] = record
            }
        }
        return merged.values.sortedWith(compareBy({ it.date }, { it.user }))
    }

    /** 全序：时刻早者胜出；时刻相同则比较规范化 JSON，保证两端结果一致。 */
    fun less(a: Record, b: Record): Boolean =
        if (a.checkedAt != b.checkedAt) {
            a.checkedAt < b.checkedAt
        } else {
            PackageCodec.canonical(a) < PackageCodec.canonical(b)
        }
}
