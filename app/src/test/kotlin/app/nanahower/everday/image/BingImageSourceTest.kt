package app.nanahower.everday.image

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    private fun source(fetcher: HttpFetcher, cache: DailyImageCache) =
        BingImageSource(cache, fetcher, today = { today })

    @Test
    fun `parses the urlbase into a fixed size image path`() {
        val json = """
            {"images":[{"startdate":"20261207","url":"/th?id=OHR.Sample_ZH-CN123_1920x1080.jpg&rf=x",
            "urlbase":"/th?id=OHR.Sample_ZH-CN123","copyright":"© someone"}]}
        """.trimIndent()

        assertEquals("/th?id=OHR.Sample_ZH-CN123_1920x1080.jpg", BingImageSource.parseImagePath(json))
    }

    @Test
    fun `falls back to the url field when urlbase is missing`() {
        val json = """{"images":[{"url":"/th?id=OHR.Only_1920x1080.jpg"}]}"""

        assertEquals("/th?id=OHR.Only_1920x1080.jpg", BingImageSource.parseImagePath(json))
    }

    @Test
    fun `returns null for malformed json`() {
        assertNull(BingImageSource.parseImagePath("not json"))
        assertNull(BingImageSource.parseImagePath("""{"images":[]}"""))
    }

    @Test
    fun `loads and caches today's image`() {
        val cache = DailyImageCache(context, "bing-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.apiUrl(0)] = """{"images":[{"urlbase":"/th?id=OHR.A"}]}"""
        fetcher.bytes["https://www.bing.com/th?id=OHR.A_1920x1080.jpg"] = pngBytes()

        val image = runBlockingLoad(source(fetcher, cache), today)

        assertNotNull(image)
        assertEquals(true, cache.isCached(today))
    }

    @Test
    fun `uses the cache instead of fetching twice`() {
        val cache = DailyImageCache(context, "bing-cache-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.apiUrl(1)] = """{"images":[{"urlbase":"/th?id=OHR.B"}]}"""
        fetcher.bytes["https://www.bing.com/th?id=OHR.B_1920x1080.jpg"] = pngBytes()
        val yesterday = today.minusDays(1)
        val subject = source(fetcher, cache)

        runBlockingLoad(subject, yesterday)
        val callsAfterFirst = fetcher.textCalls

        val second = runBlockingLoad(subject, yesterday)

        assertNotNull(second)
        assertEquals(callsAfterFirst, fetcher.textCalls)
    }

    @Test
    fun `dates older than a week are not fetchable`() {
        val cache = DailyImageCache(context, "bing-old-test")
        val fetcher = FakeFetcher()

        assertNull(runBlockingLoad(source(fetcher, cache), today.minusDays(8)))
        assertEquals(0, fetcher.textCalls)
        assertEquals(0, fetcher.byteCalls)
    }

    @Test
    fun `future dates are not fetchable`() {
        val cache = DailyImageCache(context, "bing-future-test")
        val fetcher = FakeFetcher()

        assertNull(runBlockingLoad(source(fetcher, cache), today.plusDays(1)))
        assertEquals(0, fetcher.textCalls)
    }

    @Test
    fun `api url embeds the day offset`() {
        assertEquals(
            "https://www.bing.com/HPImageArchive.aspx?format=js&idx=3&n=1&mkt=zh-CN",
            BingImageSource.apiUrl(3),
        )
    }

    @Test
    fun `parses the copyright line as credit`() {
        val json = """{"images":[{"urlbase":"/th?id=OHR.A","copyright":"阿波罗神庙 (© ozgurdonmaz/Getty Images)"}]}"""

        assertEquals("阿波罗神庙 (© ozgurdonmaz/Getty Images)", BingImageSource.parseCredit(json))
    }

    @Test
    fun `missing copyright yields no credit`() {
        assertNull(BingImageSource.parseCredit("""{"images":[{"urlbase":"/th?id=OHR.A"}]}"""))
        assertNull(BingImageSource.parseCredit("not json"))
    }

    @Test
    fun `credit is cached together with the image`() {
        val cache = DailyImageCache(context, "bing-credit-test")
        val fetcher = FakeFetcher()
        fetcher.texts[BingImageSource.apiUrl(0)] =
            """{"images":[{"urlbase":"/th?id=OHR.C","copyright":"© Someone"}]}"""
        fetcher.bytes["https://www.bing.com/th?id=OHR.C_1920x1080.jpg"] = pngBytes()
        val subject = source(fetcher, cache)

        runBlockingLoad(subject, today)

        assertEquals("© Someone", cache.readCredit(today))
        assertEquals("© Someone", subject.credit(today))
    }
}

private fun runBlockingLoad(source: BingImageSource, date: LocalDate) =
    kotlinx.coroutines.runBlocking {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { source.load(date) }
    }
