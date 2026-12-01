package app.nanahower.everday.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [RecordEntity::class], version = 1, exportSchema = true)
abstract class EverDayDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao

    companion object {
        fun create(context: Context): EverDayDatabase =
            Room.databaseBuilder(context, EverDayDatabase::class.java, "ever-day.db")
                .build()
    }
}
