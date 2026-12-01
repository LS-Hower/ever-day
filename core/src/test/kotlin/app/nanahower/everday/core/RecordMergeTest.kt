package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecordMergeTest {

    private val deviceA = "a3f9c1d2e7b4"
    private val deviceB = "7c2b90aa31d8"

    private fun record(
        date: String,
        time: String,
        user: String = deviceA,
        tz: Int = 480,
        reset: Int = 0,
    ) = Record(
        user = user,
        date = LocalDate.parse(date),
        checkedAt = Instant.parse(time),
        tzOffsetMinutes = tz,
        resetOffsetMinutes = reset,
    )

    @Test
    fun `case 1 empty package changes nothing`() {
        val local = listOf(record("2026-12-10", "2026-12-10T00:42:11Z"))

        assertEquals(local, RecordMerge.merge(local, emptyList()))
    }

    @Test
    fun `case 2 new keys are added`() {
        val local = listOf(record("2026-12-10", "2026-12-10T00:42:11Z"))
        val incoming = listOf(record("2026-12-11", "2026-12-11T00:42:11Z"))

        val merged = RecordMerge.merge(local, incoming)

        assertEquals(2, merged.size)
        assertTrue(merged.any { it.date == LocalDate.of(2026, 12, 11) })
    }

    @Test
    fun `case 3 earlier timestamp wins`() {
        val local = listOf(record("2026-12-10", "2026-12-10T10:00:00Z"))
        val incoming = listOf(record("2026-12-10", "2026-12-10T01:00:00Z"))

        assertEquals(incoming, RecordMerge.merge(local, incoming))
    }

    @Test
    fun `case 4 earlier local record is kept`() {
        val local = listOf(record("2026-12-10", "2026-12-10T01:00:00Z"))
        val incoming = listOf(record("2026-12-10", "2026-12-10T10:00:00Z"))

        assertEquals(local, RecordMerge.merge(local, incoming))
    }

    @Test
    fun `case 5 identical records are idempotent`() {
        val local = listOf(record("2026-12-10", "2026-12-10T01:00:00Z"))

        assertEquals(local, RecordMerge.merge(local, local))
    }

    @Test
    fun `case 6 importing same package twice equals importing once`() {
        val local = listOf(record("2026-12-10", "2026-12-10T01:00:00Z"))
        val incoming = listOf(record("2026-12-11", "2026-12-11T01:00:00Z"))

        val once = RecordMerge.merge(local, incoming)
        val twice = RecordMerge.merge(once, incoming)

        assertEquals(once, twice)
    }

    @Test
    fun `case 7 two devices converge after exchanging packages`() {
        val aOnly = listOf(record("2026-12-10", "2026-12-10T01:00:00Z", user = deviceA))
        val bOnly = listOf(record("2026-12-10", "2026-12-10T02:00:00Z", user = deviceB))

        val aAfterImport = RecordMerge.merge(aOnly, bOnly)
        val bAfterImport = RecordMerge.merge(bOnly, aOnly)

        assertEquals(aAfterImport, bAfterImport)
        assertEquals(2, aAfterImport.size)
    }

    @Test
    fun `case 9 duplicates inside one package collapse to earliest`() {
        val first = record("2026-12-10", "2026-12-10T05:00:00Z")
        val second = record("2026-12-10", "2026-12-10T01:00:00Z")

        val merged = RecordMerge.merge(emptyList(), listOf(first, second))

        assertEquals(1, merged.size)
        assertEquals(second.checkedAt, merged.single().checkedAt)
    }

    @Test
    fun `same timestamp but different offsets resolves deterministically`() {
        val a = record("2026-12-10", "2026-12-10T01:00:00Z", tz = 480, reset = 0)
        val b = record("2026-12-10", "2026-12-10T01:00:00Z", tz = -300, reset = 60)

        val forward = RecordMerge.merge(listOf(a), listOf(b))
        val backward = RecordMerge.merge(listOf(b), listOf(a))

        assertEquals(forward, backward)
        assertEquals(1, forward.size)
    }

    @Test
    fun `merge never drops existing history`() {
        val local = listOf(record("2026-12-01", "2026-12-01T01:00:00Z"))
        val incoming = listOf(record("2026-12-02", "2026-12-02T01:00:00Z"))

        val merged = RecordMerge.merge(local, incoming)

        assertTrue(merged.containsAll(local))
        assertTrue(merged.containsAll(incoming))
    }
}
