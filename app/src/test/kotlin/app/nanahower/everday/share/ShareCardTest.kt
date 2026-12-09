package app.nanahower.everday.share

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

    @Test
    fun `renders at a fixed size`() {
        val bitmap = ShareCard.render(
            date = date,
            checkedTime = "08:42",
            recordValue = 12,
            totalCheckedDays = 30,
            image = null,
            quote = "把今天过成值得记住的一天。",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        assertEquals(ShareCard.HEIGHT, bitmap.height)
        bitmap.recycle()
    }

    @Test
    fun `renders without a check-in too`() {
        val bitmap = ShareCard.render(
            date = date,
            checkedTime = null,
            recordValue = 0,
            totalCheckedDays = 0,
            image = null,
            quote = "",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        bitmap.recycle()
    }

    @Test
    fun `renders with a daily image`() {
        val image = app.nanahower.everday.ui.ArtImageRenderer.render(seed = -6L)

        val bitmap = ShareCard.render(
            date = date,
            checkedTime = "08:42",
            recordValue = 3,
            totalCheckedDays = 7,
            image = image,
            quote = "慢一点也没关系。",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        bitmap.recycle()
    }

    @Test
    fun `renders with a credit line`() {
        val bitmap = ShareCard.render(
            date = date,
            checkedTime = "08:42",
            recordValue = 5,
            totalCheckedDays = 9,
            image = null,
            quote = "今天也在这里。",
            sourceName = "必应每日一图",
            credit = "阿波罗神庙 (© ozgurdonmaz/Getty Images)",
        )

        assertEquals(ShareCard.WIDTH, bitmap.width)
        bitmap.recycle()
    }

    @Test
    fun `file name carries the date`() {
        assertEquals("ever-day-20261209.png", ShareCard.fileName(date))
        assertTrue(ShareCard.fileName(date).endsWith(".png"))
    }
}
