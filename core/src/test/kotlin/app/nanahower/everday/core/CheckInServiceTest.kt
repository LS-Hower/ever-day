package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CheckInServiceTest {

    private val user = "a3f9c1d2e7b4"

    private fun service(store: RecordStore = InMemoryRecordStore()) = CheckInService(store)

    @Test
    fun `first check-in creates one record`() {
        val store = InMemoryRecordStore()
        val now = Instant.parse("2026-12-10T00:42:11Z")

        val result = service(store).checkIn(user, now, tzOffsetMinutes = 480, resetOffsetMinutes = 0)

        assertEquals(false, result.alreadyChecked)
        assertEquals(LocalDate.of(2026, 12, 10), result.record.date)
        assertEquals(now, result.record.checkedAt)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `second check-in in the same window is idempotent`() {
        val store = InMemoryRecordStore()
        val first = Instant.parse("2026-12-10T00:42:11Z")
        val second = Instant.parse("2026-12-10T09:00:00Z")
        val subject = service(store)

        val created = subject.checkIn(user, first, 480, 0)
        val again = subject.checkIn(user, second, 480, 0)

        assertEquals(false, created.alreadyChecked)
        assertEquals(true, again.alreadyChecked)
        assertEquals(first, again.record.checkedAt)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `reset offset moves the attribution date`() {
        val store = InMemoryRecordStore()
        // 东八区 2026-12-11 03:00，重置偏移 8 小时后仍算 12-10
        val now = Instant.parse("2026-12-10T19:00:00Z")

        val result = service(store).checkIn(user, now, tzOffsetMinutes = 480, resetOffsetMinutes = 480)

        assertEquals(LocalDate.of(2026, 12, 10), result.record.date)
        assertEquals(480, result.record.resetOffsetMinutes)
    }

    @Test
    fun `checked timestamp is truncated to seconds`() {
        val now = Instant.parse("2026-12-10T00:42:11.987654321Z")

        val result = service().checkIn(user, now, 480, 0)

        assertEquals(Instant.parse("2026-12-10T00:42:11Z"), result.record.checkedAt)
    }

    @Test
    fun `record value counts a fresh streak`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, Instant.parse("2026-12-09T01:00:00Z"), 480, 0)
        subject.checkIn(user, Instant.parse("2026-12-10T01:00:00Z"), 480, 0)

        assertEquals(2, subject.recordValueAt(user, LocalDate.of(2026, 12, 10)))
        assertEquals(2, subject.totalCheckedDays(user))
    }

    @Test
    fun `record value decays after a missed day`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, Instant.parse("2026-12-09T01:00:00Z"), 480, 0)
        subject.checkIn(user, Instant.parse("2026-12-10T01:00:00Z"), 480, 0)

        assertEquals(1, subject.recordValueAt(user, LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun `users do not affect each other`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, Instant.parse("2026-12-10T01:00:00Z"), 480, 0)

        assertNull(subject.recordOf("7c2b90aa31d8", LocalDate.of(2026, 12, 10)))
        assertEquals(0, subject.recordValueAt("7c2b90aa31d8", LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `records are found by user and date`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, Instant.parse("2026-12-10T01:00:00Z"), 480, 0)

        val found = subject.recordOf(user, LocalDate.of(2026, 12, 10))

        assertTrue(found != null)
        assertEquals(found, store.find(user, LocalDate.of(2026, 12, 10)))
    }
}
