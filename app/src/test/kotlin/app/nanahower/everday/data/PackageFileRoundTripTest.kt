package app.nanahower.everday.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.CheckInService
import app.nanahower.everday.core.PackageFormatException
import app.nanahower.everday.core.PackageTransferService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PackageFileRoundTripTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val me = "a3f9c1d2e7b4"

    private lateinit var databaseA: EverDayDatabase
    private lateinit var databaseB: EverDayDatabase
    private lateinit var storeA: RoomRecordStore
    private lateinit var storeB: RoomRecordStore

    @Before
    fun setUp() {
        databaseA = Room.inMemoryDatabaseBuilder(context, EverDayDatabase::class.java)
            .allowMainThreadQueries().build()
        databaseB = Room.inMemoryDatabaseBuilder(context, EverDayDatabase::class.java)
            .allowMainThreadQueries().build()
        storeA = RoomRecordStore(databaseA.recordDao())
        storeB = RoomRecordStore(databaseB.recordDao())
    }

    @After
    fun tearDown() {
        databaseA.close()
        databaseB.close()
    }

    private fun tempUri(name: String = "ever-day-test.everday"): Uri =
        Uri.fromFile(File(context.cacheDir, name))

    @Test
    fun `exported file can be imported into another database`() {
        val checkIn = CheckInService(storeA)
        checkIn.checkIn(me, Instant.parse("2026-12-10T00:42:11Z"), 480, 0, 0, LocalDate.of(2026, 12, 10))
        checkIn.checkIn(me, Instant.parse("2026-12-11T01:00:00Z"), 480, 0, 0, LocalDate.of(2026, 12, 11))

        val transferA = PackageTransferService(storeA, appVersion = "0.1.0")
        val uri = tempUri()
        PackageFileIo.write(context, uri, transferA.exportText(me))

        val text = PackageFileIo.read(context, uri)
        val report = PackageTransferService(storeB, appVersion = "0.1.0").importText(text)

        assertEquals(2, report.added)
        assertEquals(storeA.all().toSet(), storeB.all().toSet())
        assertEquals(LocalDate.of(2026, 12, 10), storeB.all().first().date)
    }

    @Test
    fun `importing the same file twice changes nothing`() {
        CheckInService(storeA).checkIn(me, Instant.parse("2026-12-10T00:42:11Z"), 480, 0, 0, LocalDate.of(2026, 12, 10))
        val uri = tempUri("twice.everday")
        PackageFileIo.write(context, uri, PackageTransferService(storeA, "0.1.0").exportText(me))

        val transferB = PackageTransferService(storeB, "0.1.0")
        transferB.importText(PackageFileIo.read(context, uri))
        val second = transferB.importText(PackageFileIo.read(context, uri))

        assertEquals(0, second.added)
        assertEquals(0, second.replaced)
        assertEquals(1, second.unchanged)
    }

    @Test
    fun `invalid file is rejected and local records survive`() {
        CheckInService(storeB).checkIn(me, Instant.parse("2026-12-10T00:42:11Z"), 480, 0, 0, LocalDate.of(2026, 12, 10))
        val uri = tempUri("broken.everday")
        PackageFileIo.write(context, uri, """{"format":"not-a-package"}""")

        assertThrows(PackageFormatException::class.java) {
            PackageTransferService(storeB, "0.1.0").importText(PackageFileIo.read(context, uri))
        }
        assertEquals(1, storeB.all().size)
    }

    @Test
    fun `written file is utf8 json`() {
        val uri = tempUri("utf8.everday")

        PackageFileIo.write(context, uri, PackageTransferService(storeA, "0.1.0").exportText(me))

        val raw = File(context.cacheDir, "utf8.everday").readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"format\": \"everday-data-package\""))
        assertTrue(raw.contains("\"formatVersion\": 1"))
    }
}
