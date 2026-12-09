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
class WikimediaImageSourceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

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

        override suspend fun getText(url: String): String? = texts[url]
        override suspend fun getBytes(url: String): ByteArray? = bytes[url]
    }

    private fun load(source: WikimediaImageSource, date: LocalDate) =
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { source.load(date) }
        }

    @Test
    fun `feed url uses the dashed path`() {
        assertEquals(
            "https://api.wikimedia.org/feed/v1/wikipedia/en/featured/2026/12/09",
            WikimediaImageSource.feedUrl(LocalDate.of(2026, 12, 9)),
        )
    }

    @Test
    fun `prefers the 960px thumbnail over the huge original`() {
        val json = """
            {"image":{"image":{"source":"https://upload.wikimedia.org/original.jpg"},
            "thumbnail":{"source":"https://upload.wikimedia.org/thumb.jpg"}}}
        """.trimIndent()

        assertEquals("https://upload.wikimedia.org/thumb.jpg", WikimediaImageSource.parseImageUrl(json))
    }

    @Test
    fun `falls back to the original when there is no thumbnail`() {
        val json = """{"image":{"image":{"source":"https://upload.wikimedia.org/original.jpg"}}}"""

        assertEquals("https://upload.wikimedia.org/original.jpg", WikimediaImageSource.parseImageUrl(json))
    }

    @Test
    fun `missing image section yields null`() {
        assertNull(WikimediaImageSource.parseImageUrl("""{"tfa":{"title":"x"}}"""))
        assertNull(WikimediaImageSource.parseImageUrl("nonsense"))
    }

    @Test
    fun `loads and caches an image`() {
        val date = LocalDate.of(2026, 12, 9)
        val cache = DailyImageCache(context, "wikimedia-test")
        val fetcher = FakeFetcher()
        fetcher.texts[WikimediaImageSource.feedUrl(date)] =
            """{"image":{"image":{"source":"https://upload.wikimedia.org/a.jpg"}}}"""
        fetcher.bytes["https://upload.wikimedia.org/a.jpg"] = pngBytes()

        val image = load(WikimediaImageSource(cache, fetcher), date)

        assertNotNull(image)
        assertEquals(true, cache.isCached(date))
    }

    @Test
    fun `future dates are not fetched`() {
        val cache = DailyImageCache(context, "wikimedia-future-test")
        val fetcher = FakeFetcher()

        assertNull(load(WikimediaImageSource(cache, fetcher), LocalDate.now().plusDays(1)))
    }

    @Test
    fun `network failure returns null`() {
        val cache = DailyImageCache(context, "wikimedia-fail-test")
        val fetcher = FakeFetcher()

        assertNull(load(WikimediaImageSource(cache, fetcher), LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun `credit combines artist license and commons`() {
        val json = """
            {"image":{"artist":{"text":"Giles Laurent"},"license":{"type":"CC BY-SA 4.0"},
            "thumbnail":{"source":"https://upload.wikimedia.org/t.jpg"}}}
        """.trimIndent()

        assertEquals(
            "Giles Laurent · CC BY-SA 4.0",
            WikimediaImageSource.parseCredit(json),
        )
    }

    @Test
    fun `credit falls back when the license is missing`() {
        val json = """{"image":{"artist":{"text":"Anonymous"}}}"""

        assertEquals("Anonymous", WikimediaImageSource.parseCredit(json))
    }

    @Test
    fun `credit is null when there is no image section`() {
        assertNull(WikimediaImageSource.parseCredit("""{"tfa":{"title":"x"}}"""))
        assertNull(WikimediaImageSource.parseCredit("nonsense"))
    }

    @Test
    fun `credit is cached with the image`() {
        val date = LocalDate.of(2026, 12, 9)
        val cache = DailyImageCache(context, "wikimedia-credit-test")
        val fetcher = FakeFetcher()
        fetcher.texts[WikimediaImageSource.feedUrl(date)] =
            """{"image":{"artist":{"text":"Someone"},"license":{"type":"CC BY 4.0"},
            "thumbnail":{"source":"https://upload.wikimedia.org/b.jpg"}}}"""
        fetcher.bytes["https://upload.wikimedia.org/b.jpg"] = pngBytes()
        val subject = WikimediaImageSource(cache, fetcher)

        load(subject, date)

        assertEquals("Someone · CC BY 4.0", subject.credit(date))
    }

    @Test
    fun `network failures surface instead of looking like an empty day`() {
        val cache = DailyImageCache(context, "wikimedia-throw-test")
        val fetcher = object : HttpFetcher {
            override suspend fun getText(url: String): String? = throw java.io.IOException("offline")
            override suspend fun getBytes(url: String): ByteArray? = throw java.io.IOException("offline")
        }

        val result = runCatching { load(WikimediaImageSource(cache, fetcher), LocalDate.of(2026, 12, 9)) }

        assertTrue(result.isFailure)
    }
}
