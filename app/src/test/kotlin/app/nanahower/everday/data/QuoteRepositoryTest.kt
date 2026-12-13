package app.nanahower.everday.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.QuotePickerV1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuoteRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `loads the embedded quote asset`() {
        val quotes = QuoteRepository(context).quotes()

        assertTrue("句子库太小：${quotes.size}", quotes.size > 1000)
        assertTrue(quotes.all { it.text.isNotBlank() })
    }

    @Test
    fun `manifest records where the data came from`() {
        val manifest = QuoteRepository(context).manifest()

        assertNotNull(manifest)
        assertTrue(manifest!!.count >= 1000)
        assertTrue(manifest.sourceCommit.isNotBlank())
        assertEquals("AGPL-3.0", manifest.license)
        // 当前是草稿快照 v0，正式冻结版本才会是 v1
        assertEquals(0, manifest.version)
    }

    @Test
    fun `picking is deterministic and inside the library`() {
        val quotes = QuoteRepository(context).quotes()
        val date = LocalDate.of(2026, 12, 9)

        val first = QuotePickerV1.pickFor(date, quotes)
        val second = QuoteRepository(context).quotes().let { QuotePickerV1.pickFor(date, it) }

        assertEquals(first, second)
        assertTrue(quotes.contains(first))
    }
}
