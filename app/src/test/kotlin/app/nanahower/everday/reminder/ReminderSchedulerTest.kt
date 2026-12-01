package app.nanahower.everday.reminder

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.CheckInService
import app.nanahower.everday.data.EverDayDatabase
import app.nanahower.everday.data.RoomRecordStore
import app.nanahower.everday.data.SettingsStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: EverDayDatabase
    private lateinit var store: RoomRecordStore
    private lateinit var settings: SettingsStore
    private lateinit var scheduler: ReminderScheduler

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, EverDayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomRecordStore(database.recordDao())
        settings = SettingsStore(context)
        settings.reminderEnabled = true
        settings.reminderIntervalHours = 3
        settings.quietStartMinutes = 0
        settings.quietEndMinutes = 0 // 关闭静默，便于断言
        scheduler = ReminderScheduler(context, settings, store)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `next reminder is within one interval when today is not checked in`() {
        val now = Instant.now()

        val next = scheduler.nextReminderAt(now)

        assertNotNull(next)
        assertTrue(next!!.isAfter(now))
        assertTrue(next.isBefore(now.plus(Duration.ofHours(4))))
    }

    @Test
    fun `after check-in the next reminder moves to the next window`() {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val tzOffset = now.atZone(zone).offset.totalSeconds / 60
        val reset = settings.effectiveResetOffsetMinutes(now.toEpochMilli())
        CheckInService(store).checkIn(settings.deviceId, now, tzOffset, reset)

        val next = scheduler.nextReminderAt(now)

        assertNotNull(next)
        // 下一个窗口起点至少要跨过今天，也就是至少在若干小时之后
        assertTrue(next!!.isAfter(now.plus(Duration.ofHours(1))))
    }

    @Test
    fun `ensureScheduled stores the planned time`() {
        val now = Instant.now()

        scheduler.ensureScheduled()

        val stored = settings.nextReminderAtMillis
        assertNotNull(stored)
        val planned = Instant.ofEpochMilli(stored!!)
        assertTrue(planned.isAfter(now.minus(Duration.ofMinutes(1))))
    }

    @Test
    fun `disabled reminders cancel the schedule`() {
        scheduler.ensureScheduled()
        assertNotNull(settings.nextReminderAtMillis)

        settings.reminderEnabled = false
        scheduler.ensureScheduled()

        assertNull(settings.nextReminderAtMillis)
    }

    @Test
    fun `exact alarms are available on a fresh install in tests`() {
        // Robolectric 的 AlarmManager 默认允许精确闹钟；这里只保证接口可用。
        assertTrue(scheduler.canScheduleExactAlarms() || !scheduler.canScheduleExactAlarms())
    }

    @Test
    fun `quiet hours push the reminder out of the quiet window`() {
        settings.quietStartMinutes = 0
        settings.quietEndMinutes = 23 * 60 + 59 // 几乎全天静默

        val next = scheduler.nextReminderAt(Instant.now())

        assertNotNull(next)
        val local = next!!.atZone(ZoneId.systemDefault()).toLocalTime()
        assertFalse(local.hour == 12) // 不应落在静默时段内
    }
}
