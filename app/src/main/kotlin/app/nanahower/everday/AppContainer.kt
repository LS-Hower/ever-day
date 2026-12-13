package app.nanahower.everday

import android.app.Application
import android.content.Context
import app.nanahower.everday.core.CheckInService
import app.nanahower.everday.core.PackageTransferService
import app.nanahower.everday.data.EverDayDatabase
import app.nanahower.everday.data.QuoteRepository
import app.nanahower.everday.data.RoomRecordStore
import app.nanahower.everday.data.SettingsStore
import app.nanahower.everday.image.DailyImageSources

/**
 * 手写依赖容器：这个规模的 app 不需要 DI 框架。
 */
class AppContainer(context: Context) {

    /** 供文件读写（contentResolver）使用。 */
    val applicationContext: Context = context.applicationContext

    private val database: EverDayDatabase = EverDayDatabase.create(applicationContext)

    val settings: SettingsStore = SettingsStore(applicationContext)

    /** 内嵌的句子库（一言快照），只读。 */
    val quotes: QuoteRepository = QuoteRepository(applicationContext)

    val recordStore: RoomRecordStore = RoomRecordStore(database.recordDao())

    val checkInService: CheckInService = CheckInService(recordStore)

    val packageTransfer: PackageTransferService = PackageTransferService(recordStore, BuildConfig.VERSION_NAME)

    val imageSources: DailyImageSources = DailyImageSources(applicationContext)
}

class EverDayApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }
}
