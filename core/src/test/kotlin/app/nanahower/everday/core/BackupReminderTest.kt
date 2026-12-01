package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class BackupReminderTest {

    private val now = Instant.parse("2026-12-01T00:00:00Z")

    @Test
    fun `no reminder without any records`() {
        assertNull(BackupReminder.message(lastExportAt = null, now = now, hasRecords = false))
    }

    @Test
    fun `reminds once when there are records but no export yet`() {
        val message = BackupReminder.message(lastExportAt = null, now = now, hasRecords = true)

        assertEquals(true, message!!.contains("还没导出"))
    }

    @Test
    fun `stays quiet within thirty days`() {
        val justExported = now.minus(Duration.ofDays(29))

        assertNull(BackupReminder.message(justExported, now, hasRecords = true))
    }

    @Test
    fun `reminds after thirty days`() {
        val old = now.minus(Duration.ofDays(31))

        val message = BackupReminder.message(old, now, hasRecords = true)

        assertEquals(true, message!!.contains("31 天"))
    }

    @Test
    fun `exactly thirty days still counts as stale`() {
        val edge = now.minus(Duration.ofDays(30))

        assertEquals(true, BackupReminder.message(edge, now, hasRecords = true) != null)
    }
}
