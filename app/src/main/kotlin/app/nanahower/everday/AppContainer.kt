package app.nanahower.everday

import android.app.Application
import android.content.Context
import app.nanahower.everday.core.CheckInService
import app.nanahower.everday.data.EverDayDatabase
import app.nanahower.everday.data.RoomRecordStore
import app.nanahower.everday.data.SettingsStore

/**
 * 手写依赖容器：这个规模的 app 不需要 DI 框架。
 */
class AppContainer(context: Context) {

    private val applicationContext: Context = context.applicationContext

    private val database: EverDayDatabase = EverDayDatabase.create(applicationContext)

    val settings: SettingsStore = SettingsStore(applicationContext)

    val recordStore: RoomRecordStore = RoomRecordStore(database.recordDao())

    val checkInService: CheckInService = CheckInService(recordStore)
}

class EverDayApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }
}
