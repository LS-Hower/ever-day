package app.nanahower.everday.image

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyImageCacheTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val day0 = LocalDate.of(2026, 1, 1)

    @Test
    fun `drops the oldest days once the limit is exceeded`() {
        val cache = DailyImageCache(context, "evict", maxBytes = 900)

        repeat(4) { offset ->
            cache.writeBytes(day0.plusDays(offset.toLong()), ByteArray(400))
        }

        assertTrue(cache.totalBytes() <= 900)
        assertFalse(cache.isCached(day0))
        assertFalse(cache.isCached(day0.plusDays(1)))
        assertTrue(cache.isCached(day0.plusDays(2)))
        assertTrue(cache.isCached(day0.plusDays(3)))
    }

    @Test
    fun `credit files count towards the limit and go with their day`() {
        // 两天各 300 B 图 + 少量出处文本，共约 619 B；上限 450 B 只能留下较新的一天。
        val cache = DailyImageCache(context, "evict-credit", maxBytes = 450)

        cache.writeBytes(day0, ByteArray(300))
        cache.writeCredit(day0, "someone")
        cache.writeBytes(day0.plusDays(1), ByteArray(300))
        cache.writeCredit(day0.plusDays(1), "someone else")

        assertTrue(cache.totalBytes() <= 450)
        assertFalse(cache.isCached(day0))
        assertNull(cache.readCredit(day0))
        assertEquals("someone else", cache.readCredit(day0.plusDays(1)))
    }

    @Test
    fun `credit round trips and survives separate instances`() {
        DailyImageCache(context, "credit").writeCredit(day0, "© someone")

        assertEquals("© someone", DailyImageCache(context, "credit").readCredit(day0))
    }

    @Test
    fun `sources are isolated from each other`() {
        DailyImageCache(context, "source-a").writeBytes(day0, ByteArray(10))

        assertTrue(DailyImageCache(context, "source-a").isCached(day0))
        assertFalse(DailyImageCache(context, "source-b").isCached(day0))
    }
}
