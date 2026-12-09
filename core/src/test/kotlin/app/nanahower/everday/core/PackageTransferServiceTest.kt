package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PackageTransferServiceTest {

    private val me = "a3f9c1d2e7b4"
    private val peer = "7c2b90aa31d8"

    private fun record(
        user: String = me,
        date: String = "2026-12-10",
        time: String = "2026-12-10T01:00:00Z",
        tz: Int = 480,
        reset: Int = 0,
    ) = Record(user, LocalDate.parse(date), Instant.parse(time), tz, reset)

    private fun service(store: RecordStore, appVersion: String = "0.1.0") =
        PackageTransferService(store, appVersion)

    @Test
    fun `export contains every local record and metadata`() {
        val store = InMemoryRecordStore(listOf(record(date = "2026-12-10"), record(date = "2026-12-11")))
        val pkg = service(store).export(deviceId = me, generatedAt = Instant.parse("2026-12-12T00:00:00Z"))

        assertEquals(2, pkg.records.size)
        assertEquals(me, pkg.deviceId)
        assertEquals(Scope.FULL, pkg.scope)
        assertEquals(mapOf("image" to 1, "quote" to 1, "streak" to 1), pkg.algorithms)
        assertEquals(Instant.parse("2026-12-12T00:00:00Z"), pkg.generatedAt)
    }

    @Test
    fun `export text round trips through import`() {
        val source = InMemoryRecordStore(listOf(record(date = "2026-12-10")))
        val text = service(source).exportText(deviceId = me, generatedAt = Instant.parse("2026-12-12T00:00:00Z"))

        val target = InMemoryRecordStore()
        val report = service(target).importText(text)

        assertEquals(1, report.added)
        assertEquals(1, target.all().size)
        assertEquals(source.all(), target.all())
    }

    @Test
    fun `importing twice is idempotent`() {
        val source = InMemoryRecordStore(listOf(record(date = "2026-12-10"), record(user = peer, date = "2026-12-10")))
        val text = service(source).exportText(deviceId = me, generatedAt = Instant.parse("2026-12-12T00:00:00Z"))

        val target = InMemoryRecordStore()
        val subject = service(target)
        subject.importText(text)
        val second = subject.importText(text)

        assertEquals(0, second.added)
        assertEquals(0, second.replaced)
        assertEquals(2, second.unchanged)
        assertEquals(2, target.all().size)
    }

    @Test
    fun `import keeps the earlier timestamp`() {
        val target = InMemoryRecordStore(listOf(record(time = "2026-12-10T10:00:00Z")))
        val incoming = InMemoryRecordStore(listOf(record(time = "2026-12-10T01:00:00Z")))
        val text = service(incoming).exportText(deviceId = me)

        val report = service(target).importText(text)

        assertEquals(1, report.replaced)
        assertEquals(Instant.parse("2026-12-10T01:00:00Z"), target.find(me, LocalDate.of(2026, 12, 10))!!.checkedAt)
    }

    @Test
    fun `later record from package does not overwrite local`() {
        val target = InMemoryRecordStore(listOf(record(time = "2026-12-10T01:00:00Z")))
        val incoming = InMemoryRecordStore(listOf(record(time = "2026-12-10T10:00:00Z")))
        val text = service(incoming).exportText(deviceId = me)

        val report = service(target).importText(text)

        assertEquals(0, report.replaced)
        assertEquals(1, report.unchanged)
    }

    @Test
    fun `empty package reports empty summary`() {
        val target = InMemoryRecordStore()
        val text = service(InMemoryRecordStore()).exportText(deviceId = me)

        val report = service(target).importText(text)

        assertEquals(0, report.total)
        assertTrue(report.summary().contains("空"))
    }

    @Test
    fun `warning when a record predates the window it claims`() {
        // 东八区 12-10 的窗口最早从 12-10 00:00 开始，但打卡时刻是 12-09 08:00
        val bad = Record(me, LocalDate.of(2026, 12, 10), Instant.parse("2026-12-09T00:00:00Z"), 480, 0)
        val text = service(InMemoryRecordStore(listOf(bad))).exportText(deviceId = me)

        val report = service(InMemoryRecordStore()).importText(text)

        assertTrue(report.warnings.any { it.contains("时钟") || it.contains("时间") || it.contains("时区") })
    }

    @Test
    fun `warning when package comes from a newer app version`() {
        val text = service(InMemoryRecordStore(), appVersion = "0.9.0").exportText(deviceId = me)

        val report = service(InMemoryRecordStore(), appVersion = "0.1.0").importText(text)

        assertTrue(report.warnings.any { it.contains("更新版本") })
    }

    @Test
    fun `warning when importing an older package than the last import`() {
        val text = service(InMemoryRecordStore())
            .exportText(deviceId = me, generatedAt = Instant.parse("2026-12-01T00:00:00Z"))

        val report = service(InMemoryRecordStore())
            .importText(text, previousImportedGeneratedAt = Instant.parse("2026-12-05T00:00:00Z"))

        assertTrue(report.warnings.any { it.contains("更旧") })
    }

    @Test
    fun `malformed text throws and leaves local data untouched`() {
        val target = InMemoryRecordStore(listOf(record(date = "2026-12-10")))

        assertThrows(PackageFormatException::class.java) {
            service(target).importText("""{ "format": "nope" }""")
        }
        assertEquals(1, target.all().size)
    }

    @Test
    fun `two devices converge after exchanging packages`() {
        val a = InMemoryRecordStore(listOf(record(user = me, date = "2026-12-10")))
        val b = InMemoryRecordStore(listOf(record(user = peer, date = "2026-12-10")))

        service(b).importText(service(a).exportText(deviceId = me))
        service(a).importText(service(b).exportText(deviceId = peer))

        assertEquals(a.all().toSet(), b.all().toSet())
        assertEquals(2, a.all().size)
    }
}
