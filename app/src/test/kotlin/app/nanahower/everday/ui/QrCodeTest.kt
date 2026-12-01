package app.nanahower.everday.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import app.nanahower.everday.core.PairingIdentity
import app.nanahower.everday.core.PairingIdentityCodec
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrCodeTest {

    private fun bitmapOf(text: String, size: Int = 640): Bitmap =
        QrCode.render(text, size).asAndroidBitmap()

    /** 用 zxing 自己把图读回来，等于模拟一次真实扫码。 */
    private fun decode(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        return runCatching { MultiFormatReader().decode(binary).text }.getOrNull()
    }

    @Test
    fun `renders a square bitmap of the requested size`() {
        val bitmap = bitmapOf("hello", size = 256)

        assertEquals(256, bitmap.width)
        assertEquals(256, bitmap.height)
    }

    @Test
    fun `pairing code survives a round trip through the qr image`() {
        val identity = PairingIdentityCodec.encode(
            PairingIdentity(
                deviceId = "a3f9c1d2e7b4",
                appVersion = "0.1.0",
                createdAt = Instant.parse("2026-12-01T12:00:00Z"),
            ),
        )

        val decoded = decode(bitmapOf(identity))

        assertNotNull(decoded)
        assertEquals(identity, decoded)
        assertEquals("a3f9c1d2e7b4", PairingIdentityCodec.decode(decoded!!).deviceId)
    }

    @Test
    fun `different pairing codes produce different images`() {
        val first = bitmapOf("""{"format":"everday-identity","formatVersion":1,"deviceId":"a3f9c1d2e7b4"}""", 256)
        val second = bitmapOf("""{"format":"everday-identity","formatVersion":1,"deviceId":"7c2b90aa31d8"}""", 256)

        // 四角的定位图案一样，必须比较整张图而不是某一行。
        assertNotEquals(pixelsOf(first).toList(), pixelsOf(second).toList())
    }

    private fun pixelsOf(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }
}
