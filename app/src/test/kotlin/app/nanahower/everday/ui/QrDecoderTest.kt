package app.nanahower.everday.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.PairingIdentity
import app.nanahower.everday.core.PairingIdentityCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrDecoderTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val code = PairingIdentityCodec.encode(
        PairingIdentity(
            deviceId = "a3f9c1d2e7b4",
            appVersion = "0.1.0",
            createdAt = Instant.parse("2026-12-01T12:00:00Z"),
        ),
    )

    @Test
    fun `decodes a rendered pairing code`() {
        val bitmap = QrCode.render(code, 640).asAndroidBitmap()

        assertEquals(code, QrDecoder.decode(bitmap))
    }

    @Test
    fun `decodes from a png file like the gallery picker would`() {
        val file = File(context.cacheDir, "pairing.png")
        QrCode.render(code, 640).asAndroidBitmap()
            .compress(Bitmap.CompressFormat.PNG, 100, file.outputStream())

        val decoded = QrDecoder.decode(context, Uri.fromFile(file))

        assertEquals(code, decoded)
    }

    @Test
    fun `returns null when there is no code in the image`() {
        val blank = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)

        assertNull(QrDecoder.decode(blank))
    }

    @Test
    fun `decodes a code embedded in a phone screenshot`() {
        val qr = QrCode.render(code, 640).asAndroidBitmap()
        val canvasWidth = 1080
        val canvasHeight = 1600

        val canvasPixels = IntArray(canvasWidth * canvasHeight) { 0xFFF6F3EC.toInt() }
        val qrPixels = IntArray(qr.width * qr.height)
        qr.getPixels(qrPixels, 0, qr.width, 0, 0, qr.width, qr.height)

        val offsetX = 220
        val offsetY = 480
        for (y in 0 until qr.height) {
            System.arraycopy(qrPixels, y * qr.width, canvasPixels, (offsetY + y) * canvasWidth + offsetX, qr.width)
        }

        val screenshot = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        screenshot.setPixels(canvasPixels, 0, canvasWidth, 0, 0, canvasWidth, canvasHeight)

        assertEquals(code, QrDecoder.decode(screenshot))
    }

    @Test
    fun `decodes a code that was scaled down on screen`() {
        val qr = QrCode.render(code, 640).asAndroidBitmap()
        val scaled = Bitmap.createScaledBitmap(qr, 320, 320, true)

        assertEquals(code, QrDecoder.decode(scaled))
    }
}
