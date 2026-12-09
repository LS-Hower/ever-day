package app.nanahower.everday.image

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BingImageSourceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 9)

    /** 两天的归档：12-08 与 12-09。 */
    private val archiveJson = """
        {"images":[
          {"startdate":"20261209","urlbase":"/th?id=OHR.Today","copyright":"今天的图 (© A)"},
          {"startdate":"20261208","urlbase":"/th?id=OHR.Yesterday","copyright":"昨天的图 (© B)"}
        ]}
    """.trimIndent()

    private fun pngBytes(size: Int = 16): ByteArray {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private class FakeFetcher : HttpFetcher {
        val texts = mutableMapOf<String, String>()
        val bytes = mutableMapOf<String, ByteArray>()
        var textCalls = 0
        var byteCalls = 0

        override suspend fun getText(url: String): String? {
            textCalls += 1
            return texts[url]
        }

        override suspend fun getBytes(url: String): ByteArray? {
            byteCalls += 1
            return bytes[url]
        }
    }

    private fun load(source: BingImageSource, date: LocalDate) =
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { source.load(date) }
        }

    @Test
    fun `picks the entry whose startdate matches`() {
        val entry = BingImageSource.parseEntryForDate(archiveJson, today)

        assertNotNull(entry)
        assertEquals("/th?id=OHR.Today_1920x1080.jpg", entry!!.path)
        assertEquals("今天的图 (© A)", entry.credit)
    }

    @Test
    fun `picks an older entry by its own date rather than by day offset`() {
        val entry = BingImageSource.parseEntryForDate(archiveJson, today.minusDays(1))

        assertEquals("/th?id=OHR.Yesterday_1920x1080.jpg", entry!!.path)
        assertEquals("昨天的图 (© B)", entry!!.credit)
    }

    @Test
    fun `returns null when the date is not in the archive`() {
        assertNull(BingImageSource.parseEntryForDate(archiveJson, today.minusDays(3)))
        assertNull(BingImageSource.parseEntryForDate("not json", today))
        assertNull(BingImageSource.parseEntryForDate("""{"images":[]}""", today))
    }

    @Test
    fun `archive url asks for eight days at once`() {
        assertTrue(BingImageSource.ARCHIVE_URL.contains("n=8"))
        assertTrue(BingImageSource.ARCHIVE_URL.contains("idx=0"))
    }

    @Test
    fun `loads the image for the requested date`() {
        val cache = DailyImageCache(context, "bing-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.ARCHIVE_URL] = archiveJson
        fetcher.bytes["https://www.bing.com/th?id=OHR.Yesterday_1920x1080.jpg"] = pngBytes()
        val subject = BingImageSource(cache, fetcher, today = { today })

        val image = load(subject, today.minusDays(1))

        assertNotNull(image)
        assertEquals(true, cache.isCached(today.minusDays(1)))
        assertEquals("昨天的图 (© B)", subject.credit(today.minusDays(1)))
    }

    @Test
    fun `uses the cache instead of fetching twice`() {
        val cache = DailyImageCache(context, "bing-cache-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.ARCHIVE_URL] = archiveJson
        fetcher.bytes["https://www.bing.com/th?id=OHR.Today_1920x1080.jpg"] = pngBytes()
        val subject = BingImageSource(cache, fetcher, today = { today })

        load(subject, today)
        val callsAfterFirst = fetcher.textCalls
        val second = load(subject, today)

        assertNotNull(second)
        assertEquals(callsAfterFirst, fetcher.textCalls)
    }

    @Test
    fun `dates outside the archive are reported as missing`() {
        val cache = DailyImageCache(context, "bing-old-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.ARCHIVE_URL] = archiveJson

        assertNull(load(BingImageSource(cache, fetcher, today = { today }), today.minusDays(8)))
        assertEquals(0, fetcher.byteCalls)
    }

    @Test
    fun `future dates are not fetched at all`() {
        val cache = DailyImageCache(context, "bing-future-test")
        val fetcher = FakeFetcher()

        assertNull(load(BingImageSource(cache, fetcher, today = { today }), today.plusDays(1)))
        assertEquals(0, fetcher.textCalls)
    }

    @Test
    fun `today falls back to the newest entry when bing lags a day`() {
        // 模拟实测情况：今天是 12-09，但归档里最新的是 12-08
        val laggingArchive = """
            {"images":[
              {"startdate":"20261208","urlbase":"/th?id=OHR.Latest","copyright":"最新一张"},
              {"startdate":"20261207","urlbase":"/th?id=OHR.Older","copyright":"更早"}
            ]}
        """.trimIndent()
        val cache = DailyImageCache(context, "bing-lag-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.ARCHIVE_URL] = laggingArchive
        fetcher.bytes["https://www.bing.com/th?id=OHR.Latest_1920x1080.jpg"] = pngBytes()

        val image = load(BingImageSource(cache, fetcher, today = { today }), today)

        assertNotNull(image)
        assertEquals("最新一张", cache.readCredit(today))
    }

    @Test
    fun `history dates never fall back to the newest entry`() {
        val laggingArchive = """{"images":[{"startdate":"20261208","urlbase":"/th?id=OHR.Latest"}]}"""
        val cache = DailyImageCache(context, "bing-strict-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.ARCHIVE_URL] = laggingArchive

        // 12-05 不在归档里，即使存在最新一张也不应拿来充数
        assertNull(load(BingImageSource(cache, fetcher, today = { today }), today.minusDays(4)))
        assertEquals(0, fetcher.byteCalls)
    }

    @Test
    fun `network failures surface instead of looking like an empty day`() {
        val cache = DailyImageCache(context, "bing-throw-test")
        val fetcher = object : HttpFetcher {
            override suspend fun getText(url: String): String? = throw java.io.IOException("offline")
            override suspend fun getBytes(url: String): ByteArray? = throw java.io.IOException("offline")
        }

        val result = runCatching { load(BingImageSource(cache, fetcher, today = { today }), today) }

        assertTrue(result.isFailure)
    }
}
