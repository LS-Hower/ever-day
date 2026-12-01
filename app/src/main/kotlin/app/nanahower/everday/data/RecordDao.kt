package app.nanahower.everday.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * 记录表访问。方法都是阻塞式的，调用方必须确保不在主线程执行。
 */
@Dao
interface RecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(record: RecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(records: List<RecordEntity>)

    @Query("SELECT * FROM records ORDER BY date ASC, user ASC")
    fun all(): List<RecordEntity>

    @Query("SELECT * FROM records WHERE user = :user AND date = :date LIMIT 1")
    fun find(user: String, date: String): RecordEntity?

    @Query("SELECT COUNT(*) FROM records WHERE user = :user")
    fun countFor(user: String): Int
}
