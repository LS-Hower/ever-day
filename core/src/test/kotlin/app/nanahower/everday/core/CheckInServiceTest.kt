package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CheckInServiceTest {

    private val user = "a3f9c1d2e7b4"
    private val tz = 480

    private fun service(store: RecordStore = InMemoryRecordStore()) = CheckInService(store)

    private fun at(text: String): Instant = Instant.parse(text)

    @Test
    fun `check-in records the target date`() {
        val store = InMemoryRecordStore()
        // 东八区 2026-12-10 08:42
        val now = at("2026-12-10T00:42:11Z")

        val outcome = service(store).checkIn(user, now, tz, 0, 0, LocalDate.of(2026, 12, 10))

        val recorded = outcome as CheckInOutcome.Recorded
        assertEquals(LocalDate.of(2026, 12, 10), recorded.record.date)
        assertEquals(now, recorded.record.checkedAt)
        assertEquals(false, recorded.backfilled)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `second check-in on the same date is idempotent`() {
        val store = InMemoryRecordStore()
        val first = at("2026-12-10T00:42:11Z")
        val subject = service(store)
        subject.checkIn(user, first, tz, 0, 0, LocalDate.of(2026, 12, 10))

        val again = subject.checkIn(user, at("2026-12-10T09:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 10))

        assertTrue(again is CheckInOutcome.AlreadyChecked)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `check-in before the window opens is rejected`() {
        val store = InMemoryRecordStore()
        // 东八区 12-10 07:00，开始延迟 8 小时 → 还没开门
        val now = at("2026-12-09T23:00:00Z")

        val outcome = service(store).checkIn(user, now, tz, 8, 0, LocalDate.of(2026, 12, 10))

        assertEquals(CheckInOutcome.Closed, outcome)
        assertEquals(0, store.all().size)
    }

    @Test
    fun `check-in after the window closes is rejected`() {
        val store = InMemoryRecordStore()
        // 东八区 12-12 01:00，10 日的窗口在 12-11 20:00 就关了（开始 8、结束 20）
        val now = at("2026-12-11T17:00:00Z")

        val outcome = service(store).checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 10))

        assertEquals(CheckInOutcome.Closed, outcome)
    }

    @Test
    fun `overlapping windows allow backfilling yesterday`() {
        val store = InMemoryRecordStore()
        // 东八区 12-11 12:00：10 日的窗口（收 20 点）与 11 日的窗口（开 8 点）同时开着
        val now = at("2026-12-11T04:00:00Z")
        val subject = service(store)

        val today = subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 11))
        val yesterday = subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 10))

        assertEquals(false, (today as CheckInOutcome.Recorded).backfilled)
        assertEquals(true, (yesterday as CheckInOutcome.Recorded).backfilled)
        assertEquals(2, store.all().size)
    }

    @Test
    fun `backfill candidates are the open unchecked past days`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        // 东八区 12-11 12:00；开始 8、结束 20 → 只有 10 日的窗口还开着（到 12-11 20:00）
        val now = at("2026-12-11T04:00:00Z")

        assertEquals(
            listOf(LocalDate.of(2026, 12, 10)),
            subject.backfillCandidates(user, now, tz, 8, 20, LocalDate.of(2026, 12, 11)),
        )

        subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 10))

        assertTrue(subject.backfillCandidates(user, now, tz, 8, 20, LocalDate.of(2026, 12, 11)).isEmpty())
    }

    @Test
    fun `backfill candidates disappear once everything is filled`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        val now = at("2026-12-11T04:00:00Z")

        assertTrue(subject.backfillCandidates(user, now, tz, 8, 20, LocalDate.of(2026, 12, 11)).isNotEmpty())

        subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 9))
        subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 10))

        assertNull(
            subject.backfillCandidates(user, now, tz, 8, 20, LocalDate.of(2026, 12, 11))
                .firstOrNull { it == LocalDate.of(2026, 12, 10) },
        )
    }

    @Test
    fun `backfilled is decided by comparing the local check-in day with the record date`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        val now = at("2026-12-11T04:00:00Z") // 东八区 12-11 12:00

        val outcome = subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 10)) as CheckInOutcome.Recorded

        assertTrue(outcome.backfilled)
        assertTrue(subject.isBackfilled(outcome.record))
    }

    @Test
    fun `checked timestamp is truncated to seconds`() {
        val now = at("2026-12-10T00:42:11.987654321Z")

        val outcome = service().checkIn(user, now, tz, 0, 0, LocalDate.of(2026, 12, 10))

        assertEquals(at("2026-12-10T00:42:11Z"), (outcome as CheckInOutcome.Recorded).record.checkedAt)
    }

    @Test
    fun `record value counts a fresh streak`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, at("2026-12-09T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 9))
        subject.checkIn(user, at("2026-12-10T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 10))

        assertEquals(2, subject.recordValueAt(user, LocalDate.of(2026, 12, 10)))
        assertEquals(2, subject.totalCheckedDays(user))
    }

    @Test
    fun `record value decays after a missed day`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, at("2026-12-09T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 9))
        subject.checkIn(user, at("2026-12-10T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 10))

        assertEquals(1, subject.recordValueAt(user, LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun `records are looked up by date`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, at("2026-12-10T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 10))

        val found = subject.recordOf(user, LocalDate.of(2026, 12, 10))

        assertNotNull(found)
        assertEquals(found, store.find(user, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `start delay is stored on the record`() {
        val store = InMemoryRecordStore()
        val subject = service(store)

        val outcome = subject.checkIn(
            user,
            at("2026-12-10T04:00:00Z"),
            tz,
            startDelayHours = 8,
            endDelayHours = 20,
            targetDate = LocalDate.of(2026, 12, 10),
        )

        assertEquals(480, (outcome as CheckInOutcome.Recorded).record.resetOffsetMinutes)
        assertEquals(true, store.all().isNotEmpty())
    }

    @Test
    fun `users do not affect each other`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        subject.checkIn(user, at("2026-12-10T01:00:00Z"), tz, 0, 0, LocalDate.of(2026, 12, 10))

        assertNull(subject.recordOf("7c2b90aa31d8", LocalDate.of(2026, 12, 10)))
        assertEquals(0, subject.recordValueAt("7c2b90aa31d8", LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `closed window never accepts a record`() {
        val store = InMemoryRecordStore()
        val subject = service(store)
        val now = at("2026-12-11T04:00:00Z")

        val outcome = subject.checkIn(user, now, tz, 8, 20, LocalDate.of(2026, 12, 8))

        assertEquals(CheckInOutcome.Closed, outcome)
        assertFalse(store.all().isNotEmpty())
    }
}
