package app.nanahower.everday.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import app.nanahower.everday.core.Record
import java.time.Instant
import java.time.LocalDate

/**
 * 打卡记录的持久化形态。
 *
 * 唯一键是 `(user, date)`，与数据包规范 §4 一致。
 */
@Entity(tableName = "records", primaryKeys = ["user", "date"])
data class RecordEntity(
    @ColumnInfo(name = "user") val user: String,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
    @ColumnInfo(name = "tz_offset_minutes") val tzOffsetMinutes: Int,
    @ColumnInfo(name = "reset_offset_minutes") val resetOffsetMinutes: Int,
)

fun RecordEntity.toRecord(): Record = Record(
    user = user,
    date = LocalDate.parse(date),
    checkedAt = Instant.ofEpochMilli(checkedAt),
    tzOffsetMinutes = tzOffsetMinutes,
    resetOffsetMinutes = resetOffsetMinutes,
)

fun Record.toEntity(): RecordEntity = RecordEntity(
    user = user,
    date = date.toString(),
    checkedAt = checkedAt.toEpochMilli(),
    tzOffsetMinutes = tzOffsetMinutes,
    resetOffsetMinutes = resetOffsetMinutes,
)
