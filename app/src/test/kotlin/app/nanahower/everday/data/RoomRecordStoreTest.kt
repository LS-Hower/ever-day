package app.nanahower.everday.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.CheckInOutcome
import app.nanahower.everday.core.CheckInService
import app.nanahower.everday.core.Record
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomRecordStoreTest {

    private lateinit var database: EverDayDatabase
    private lateinit var store: RoomRecordStore
    private lateinit var service: CheckInService

    private val user = "a3f9c1d2e7b4"

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, EverDayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomRecordStore(database.recordDao())
        service = CheckInService(store)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** 默认窗口是当天 00:00 到次日 00:00，测试里用整点之间的时刻。 */
    private fun checkIn(
        instant: Instant,
        target: LocalDate = LocalDate.of(2026, 12, 10),
        user: String = this.user,
    ) = service.checkIn(
        user = user,
        now = instant,
        tzOffsetMinutes = 480,
        startDelayHours = 0,
        endDelayHours = 0,
        targetDate = target,
    )

    @Test
    fun `check-in is persisted and readable again`() {
        val now = Instant.parse("2026-12-10T00:42:11Z")

        checkIn(now)

        val stored = store.find(user, LocalDate.of(2026, 12, 10))
        assertNotNull(stored)
        assertEquals(now, stored!!.checkedAt)
        assertEquals(480, stored.tzOffsetMinutes)
        assertEquals(0, stored.resetOffsetMinutes)
    }

    @Test
    fun `second check-in returns the stored record instead of adding one`() {
        checkIn(Instant.parse("2026-12-10T00:42:11Z"))

        val second = checkIn(Instant.parse("2026-12-10T09:00:00Z"))

        assertTrue(second is CheckInOutcome.AlreadyChecked)
        assertEquals(
            Instant.parse("2026-12-10T00:42:11Z"),
            (second as CheckInOutcome.AlreadyChecked).record.checkedAt,
        )
        assertEquals(1, store.all().size)
    }

    @Test
    fun `records of two devices coexist`() {
        checkIn(Instant.parse("2026-12-10T00:42:11Z"))
        checkIn(Instant.parse("2026-12-10T01:00:00Z"), user = "7c2b90aa31d8")

        assertEquals(2, store.all().size)
        assertEquals(1, service.totalCheckedDays(user))
    }

    @Test
    fun `upsert replaces the same key`() {
        val first = Record(user, LocalDate.of(2026, 12, 10), Instant.parse("2026-12-10T02:00:00Z"), 480, 0)
        val second = first.copy(checkedAt = Instant.parse("2026-12-10T01:00:00Z"))

        store.upsert(first)
        store.upsert(second)

        assertEquals(second, store.find(user, LocalDate.of(2026, 12, 10)))
        assertEquals(1, store.all().size)
    }

    @Test
    fun `all returns records ordered by date`() {
        store.upsert(Record(user, LocalDate.of(2026, 12, 11), Instant.parse("2026-12-11T01:00:00Z"), 480, 0))
        store.upsert(Record(user, LocalDate.of(2026, 12, 10), Instant.parse("2026-12-10T01:00:00Z"), 480, 0))

        val dates = store.all().map { it.date }

        assertEquals(listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11)), dates)
    }

    @Test
    fun `missing record returns null`() {
        assertNull(store.find(user, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `batch upsert imports a package worth of records`() {
        val records = (1..10).map { day ->
            Record(
                user = user,
                date = LocalDate.of(2026, 12, day),
                checkedAt = Instant.parse("2026-12-${"%02d".format(day)}T01:00:00Z"),
                tzOffsetMinutes = 480,
                resetOffsetMinutes = 0,
            )
        }

        store.upsertAll(records)

        assertEquals(10, store.all().size)
        assertEquals(10, service.totalCheckedDays(user))
    }
}
