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
    fun `first check-in records today`() {
        val store = InMemoryRecordStore()
        val now = Instant.parse("2026-12-10T00:42:11Z")

        val outcome = service(store).checkIn(user, now, tzOffsetMinutes = 480, resetOffsetMinutes = 0)

        assertTrue(outcome is CheckInOutcome.Recorded)
        val recorded = outcome as CheckInOutcome.Recorded
        assertEquals(false, recorded.backfilled)
        assertEquals(LocalDate.of(2026, 12, 10), recorded.record.date)
        assertEquals(now, recorded.record.checkedAt)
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

        assertTrue(created is CheckInOutcome.Recorded)
        assertTrue(again is CheckInOutcome.AlreadyChecked)
        assertEquals(first, (again as CheckInOutcome.AlreadyChecked).record.checkedAt)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `reset offset moves the attribution date`() {
        val store = InMemoryRecordStore()
        // 东八区 2026-12-11 03:00，重置偏移 8 小时后仍算 12-10
        val now = Instant.parse("2026-12-10T19:00:00Z")

        val outcome = service(store).checkIn(user, now, tzOffsetMinutes = 480, resetOffsetMinutes = 480)

        val recorded = outcome as CheckInOutcome.Recorded
        assertEquals(LocalDate.of(2026, 12, 10), recorded.record.date)
        assertEquals(480, recorded.record.resetOffsetMinutes)
    }

    @Test
    fun `checked timestamp is truncated to seconds`() {
        val now = Instant.parse("2026-12-10T00:42:11.987654321Z")

        val outcome = service().checkIn(user, now, 480, 0)

        assertEquals(
            Instant.parse("2026-12-10T00:42:11Z"),
            (outcome as CheckInOutcome.Recorded).record.checkedAt,
        )
    }

    @Test
    fun `backfill yesterday is allowed during today`() {
        val store = InMemoryRecordStore()
        // 东八区 2026-12-11 10:00，可以补签 12-10
        val now = Instant.parse("2026-12-11T02:00:00Z")

        val outcome = service(store).checkIn(
            user = user,
            now = now,
            tzOffsetMinutes = 480,
            resetOffsetMinutes = 0,
            targetDate = LocalDate.of(2026, 12, 10),
        )

        val recorded = outcome as CheckInOutcome.Recorded
        assertEquals(true, recorded.backfilled)
        assertEquals(LocalDate.of(2026, 12, 10), recorded.record.date)
        assertEquals(now, recorded.record.checkedAt)
    }

    @Test
    fun `backfill closes at the end of the next day`() {
        val store = InMemoryRecordStore()
        // 东八区 2026-12-12 10:00，12-10 的补签窗口已结束（截止到 12-12 00:00）
        val now = Instant.parse("2026-12-12T02:00:00Z")

        val outcome = service(store).checkIn(
            user = user,
            now = now,
            tzOffsetMinutes = 480,
            resetOffsetMinutes = 0,
            targetDate = LocalDate.of(2026, 12, 10),
        )

        assertEquals(CheckInOutcome.Closed, outcome)
        assertEquals(0, store.all().size)
    }

    @Test
    fun `future dates cannot be checked in`() {
        val store = InMemoryRecordStore()
        val now = Instant.parse("2026-12-10T02:00:00Z")

        val outcome = service(store).checkIn(
            user = user,
            now = now,
            tzOffsetMinutes = 480,
            resetOffsetMinutes = 0,
            targetDate = LocalDate.of(2026, 12, 11),
        )

        assertEquals(CheckInOutcome.Closed, outcome)
    }

    @Test
    fun `backfill candidate is yesterday when it is missing`() {
        val store = InMemoryRecordStore()
        val now = Instant.parse("2026-12-11T02:00:00Z")

        val candidate = service(store).backfillCandidate(user, now, 480, 0)

        assertEquals(LocalDate.of(2026, 12, 10), candidate)
    }

    @Test
    fun `backfill candidate disappears once yesterday is filled`() {
        val store = InMemoryRecordStore()
        val now = Instant.parse("2026-12-11T02:00:00Z")
        val subject = service(store)
        subject.checkIn(user, now, 480, 0, LocalDate.of(2026, 12, 10))

        assertNull(subject.backfillCandidate(user, now, 480, 0))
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
}
