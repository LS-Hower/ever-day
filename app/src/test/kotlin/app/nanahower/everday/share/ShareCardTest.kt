package app.nanahower.everday.share

import app.nanahower.everday.ui.ArtImageRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareCardTest {

    private val date = LocalDate.of(2026, 12, 9)

    private fun item(label: String, credit: String? = null, seed: Long = 0L) =
        ShareCard.Item(label = label, image = ArtImageRenderer.render(seed), credit = credit)

    @Test
    fun `renders a card with one source`() {
        val bitmap = ShareCard.render(
            date = date,
            checkedTime = "08:42",
            recordValue = 12,
            totalCheckedDays = 30,
            items = listOf(item("抽象图形 v1")),
            quote = "把今天过成值得记住的一天。",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        assertTrue(bitmap.height > 1200)
        bitmap.recycle()
    }

    @Test
    fun `renders without images or check-in`() {
        val bitmap = ShareCard.render(
            date = date,
            checkedTime = null,
            recordValue = 0,
            totalCheckedDays = 0,
            items = emptyList(),
            quote = "",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        assertTrue(bitmap.height > 0)
        bitmap.recycle()
    }

    @Test
    fun `two sources render side by side instead of stacking`() {
        val single = ShareCard.render(date, "08:42", 3, 7, listOf(item("抽象图形 v1")), "慢一点也没关系。")
        val pair = ShareCard.render(
            date,
            "08:42",
            3,
            7,
            listOf(item("抽象图形 v1", seed = 1), item("必应每日一图", credit = "© someone", seed = 2)),
            "慢一点也没关系。",
        )

        assertEquals(single.width, pair.width)
        // 两图并排比单图占满一行要矮
        assertTrue(pair.height < single.height)
        single.recycle()
        pair.recycle()
    }

    @Test
    fun `three sources stack into two rows`() {
        val bitmap = ShareCard.render(
            date,
            "08:42",
            1,
            1,
            listOf(item("A", seed = 1), item("B", seed = 2), item("C", seed = 3)),
            "今天也在这里。",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        assertTrue(bitmap.height > 1400)
        bitmap.recycle()
    }

    @Test
    fun `file name carries the date`() {
        assertEquals("ever-day-20261209.png", ShareCard.fileName(date))
        assertTrue(ShareCard.fileName(date).endsWith(".png"))
    }
}
