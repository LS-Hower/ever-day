package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SeedAndCalendarTest {

    @Test
    fun `base date has seed zero`() {
        assertEquals(0L, Seed.relativeDay(LocalDate.of(2026, 12, 16)))
    }

    @Test
    fun `raw document example is minus six`() {
        assertEquals(-6L, Seed.relativeDay(LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun `hash is deterministic`() {
        assertEquals(Seed.hash(-6L), Seed.hash(-6L))
        assertEquals(Seed.hash(0L), Seed.hash(0L))
    }

    @Test
    fun `adjacent days hash to unrelated values`() {
        val hashes = (-10L..10L).map { Seed.hash(it) }
        assertEquals(hashes.size, hashes.toSet().size)
    }

    @Test
    fun `negative and positive seeds are distinguishable`() {
        assertNotEquals(Seed.hash(-6L), Seed.hash(6L))
    }

    @Test
    fun `reset offset shifts the attribution date`() {
        val instant = Instant.parse("2026-12-10T19:00:00Z") // 东八区 2026-12-11 03:00

        assertEquals(LocalDate.of(2026, 12, 11), DayWindow.attributionDate(instant, 480, 0))
        assertEquals(LocalDate.of(2026, 12, 10), DayWindow.attributionDate(instant, 480, 480))
    }

    @Test
    fun `window example from requirements`() {
        // 需求 §5.3：offset 8 小时时，12-10 凌晨 03:00 打卡记到 12-09
        val instant = Instant.parse("2026-12-09T19:00:00Z") // 东八区 12-10 03:00

        assertEquals(LocalDate.of(2026, 12, 9), DayWindow.attributionDate(instant, 480, 480))
    }

    @Test
    fun `midnight belongs to the new day without offset`() {
        val instant = Instant.parse("2026-12-09T16:00:00Z") // 东八区 12-10 00:00 整

        assertEquals(LocalDate.of(2026, 12, 10), DayWindow.attributionDate(instant, 480, 0))
    }

    @Test
    fun `quote picking is deterministic and in range`() {
        val quotes = listOf("a", "b", "c", "d", "e")

        val first = QuotePickerV1.pickFor(LocalDate.of(2026, 12, 10), quotes)
        val second = QuotePickerV1.pickFor(LocalDate.of(2026, 12, 10), quotes)

        assertEquals(first, second)
        assertTrue(quotes.contains(first))
    }

    @Test
    fun `image generation is deterministic per seed`() {
        val a = ArtImageV1.render(seed = -6L, size = 32)
        val b = ArtImageV1.render(seed = -6L, size = 32)

        assertTrue(a.contentEquals(b))
        assertEquals(32 * 32, a.size)
    }

    @Test
    fun `different seeds produce different images`() {
        val a = ArtImageV1.render(seed = -6L, size = 32)
        val b = ArtImageV1.render(seed = -5L, size = 32)

        assertTrue(!a.contentEquals(b))
    }

    @Test
    fun `all pixels are opaque`() {
        val pixels = ArtImageV1.render(seed = 0L, size = 16)

        assertTrue(pixels.all { (it ushr 24) and 0xFF == 0xFF })
    }
}
