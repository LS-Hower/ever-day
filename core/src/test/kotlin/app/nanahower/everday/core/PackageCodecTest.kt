package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PackageCodecTest {

    private val deviceA = "a3f9c1d2e7b4"
    private val deviceB = "7c2b90aa31d8"

    private fun packageJson(
        formatVersion: Int = 1,
        records: String = "[]",
        extraTopLevel: String = "",
        scope: String = "full",
    ): String = """
        {
          "format": "everday-data-package",
          "formatVersion": $formatVersion,
          "generatedAt": "2026-12-01T11:30:00Z",
          "generator": { "app": "ever-day", "appVersion": "0.1.0" },
          "deviceId": "$deviceA",
          "scope": "$scope",
          $extraTopLevel
          "records": $records
        }
    """.trimIndent()

    private fun recordJson(
        user: String = deviceA,
        date: String = "2026-12-10",
        checkedAt: String = "2026-12-10T00:42:11Z",
        tz: Int = 480,
        reset: Int = 0,
        extra: String = "",
    ): String = """
        {
          "user": "$user",
          "date": "$date",
          "checkedAt": "$checkedAt",
          "tzOffsetMinutes": $tz,
          "resetOffsetMinutes": $reset
          $extra
        }
    """.trimIndent()

    @Test
    fun `example package from docs parses`() {
        val text = """
            {
              "format": "everday-data-package",
              "formatVersion": 1,
              "generatedAt": "2026-12-01T11:30:00Z",
              "generator": { "app": "ever-day", "appVersion": "0.1.0" },
              "deviceId": "a3f9c1d2e7b4",
              "scope": "full",
              "algorithms": { "image": 1, "quote": 1, "streak": 1 },
              "records": [
                {
                  "user": "a3f9c1d2e7b4",
                  "date": "2026-12-10",
                  "checkedAt": "2026-12-10T00:42:11Z",
                  "tzOffsetMinutes": 480,
                  "resetOffsetMinutes": 0
                },
                {
                  "user": "7c2b90aa31d8",
                  "date": "2026-12-10",
                  "checkedAt": "2026-12-10T13:05:40Z",
                  "tzOffsetMinutes": 480,
                  "resetOffsetMinutes": 480
                }
              ]
            }
        """.trimIndent()

        val pkg = PackageCodec.decode(text)

        assertEquals(2, pkg.records.size)
        assertEquals(deviceB, pkg.records[1].user)
        assertEquals(LocalDate.of(2026, 12, 10), pkg.records[1].date)
        assertEquals(480, pkg.records[1].resetOffsetMinutes)
        assertEquals(mapOf("image" to 1, "quote" to 1, "streak" to 1), pkg.algorithms)
    }

    @Test
    fun `encode then decode round trips`() {
        val pkg = DataPackage(
            generatedAt = Instant.parse("2026-12-01T11:30:00Z"),
            generator = Generator("ever-day", "0.1.0"),
            deviceId = deviceA,
            scope = Scope.FULL,
            algorithms = mapOf("image" to 1, "quote" to 1, "streak" to 1),
            records = listOf(
                Record(deviceA, LocalDate.of(2026, 12, 10), Instant.parse("2026-12-10T00:42:11Z"), 480, 0),
                Record(deviceB, LocalDate.of(2026, 12, 11), Instant.parse("2026-12-11T13:05:40Z"), 480, 480),
            ),
        )

        val decoded = PackageCodec.decode(PackageCodec.encode(pkg))

        assertEquals(pkg, decoded)
    }

    @Test
    fun `unknown fields are ignored`() {
        val text = packageJson(
            extraTopLevel = "\"futureField\": { \"x\": 1 },",
            records = "[${recordJson(extra = ", \"futureRecordField\": true")}]",
        )

        val pkg = PackageCodec.decode(text)

        assertEquals(1, pkg.records.size)
    }

    @Test
    fun `format version 2 is rejected`() {
        val text = packageJson(formatVersion = 2)

        val error = assertThrows(PackageFormatException::class.java) { PackageCodec.decode(text) }
        assertEquals(true, error.message!!.contains("升级"))
    }

    @Test
    fun `invalid date rejects the whole package`() {
        val text = packageJson(records = "[${recordJson(date = "2026-13-01")}]")

        assertThrows(PackageFormatException::class.java) { PackageCodec.decode(text) }
    }

    @Test
    fun `missing required field is rejected`() {
        val text = packageJson(records = """[{ "user": "$deviceA", "date": "2026-12-10" }]""")

        assertThrows(PackageFormatException::class.java) { PackageCodec.decode(text) }
    }

    @Test
    fun `offsets outside range are rejected`() {
        assertThrows(PackageFormatException::class.java) {
            PackageCodec.decode(packageJson(records = "[${recordJson(tz = 900)}]"))
        }
        assertThrows(PackageFormatException::class.java) {
            PackageCodec.decode(packageJson(records = "[${recordJson(reset = 1440)}]"))
        }
    }

    @Test
    fun `non utc timestamp is rejected`() {
        val text = packageJson(records = "[${recordJson(checkedAt = "2026-12-10T08:42:11+08:00")}]")

        assertThrows(PackageFormatException::class.java) { PackageCodec.decode(text) }
    }

    @Test
    fun `wrong format marker is rejected`() {
        val text = packageJson().replace("everday-data-package", "some-other-format")

        assertThrows(PackageFormatException::class.java) { PackageCodec.decode(text) }
    }

    @Test
    fun `empty record list is valid`() {
        val pkg = PackageCodec.decode(packageJson())

        assertEquals(emptyList<Record>(), pkg.records)
    }

    @Test
    fun `canonical form is stable and field sorted`() {
        val record = Record(deviceA, LocalDate.of(2026, 12, 10), Instant.parse("2026-12-10T00:42:11Z"), 480, 0)

        assertEquals(
            """{"checkedAt":"2026-12-10T00:42:11Z","date":"2026-12-10","resetOffsetMinutes":0,"tzOffsetMinutes":480,"user":"$deviceA"}""",
            PackageCodec.canonical(record),
        )
        assertEquals(PackageCodec.canonical(record), PackageCodec.canonical(record.copy()))
    }
}
